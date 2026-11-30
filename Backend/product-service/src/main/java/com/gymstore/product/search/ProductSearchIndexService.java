package com.gymstore.product.search;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch.indices.UpdateAliasesRequest;
import com.gymstore.product.entity.Product;
import com.gymstore.product.repository.ProductImageRepository;
import com.gymstore.product.repository.ProductRepository;
import com.gymstore.product.config.RedisConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.CacheManager;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.mapping.IndexCoordinates;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.text.Normalizer;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProductSearchIndexService {
    public static final String ALIAS = "gymstore_products_live";
    private final ElasticsearchOperations operations;
    private final ElasticsearchClient client;
    private final ProductRepository productRepository;
    private final ProductImageRepository imageRepository;
    private final ProductSearchOutbox outbox;
    private final CacheManager cacheManager;
    private final jakarta.persistence.EntityManager entityManager;

    public void index(Product product) { outbox.enqueue(product.getId()); }
    public void delete(Long productId) { outbox.enqueue(productId); }
    public void rebuildAfterCommit() { outbox.enqueue(0); }

    @Transactional
    public void processPending() {
        if (!outbox.tryLock()) return;
        var changes = outbox.pending();
        boolean rebuild = changes.stream().anyMatch(c -> c.productId() == 0)
                || !operations.indexOps(IndexCoordinates.of(ALIAS)).exists();
        if (rebuild) {
            buildAndSwitch();
            // Do not acknowledge product changes: replay latest DB state after the snapshot.
            changes.stream().filter(c -> c.productId() == 0).forEach(outbox::acknowledge);
        } else if (!changes.isEmpty()) {
            for (var change : changes) {
                var product = productRepository.findDetailById(change.productId());
                if (product.isPresent()) {
                    var p = product.get();
                    String image = p.getImages().stream().filter(i -> i.isPrimary())
                            .map(i -> i.getImageUrl()).findFirst().orElse(null);
                    operations.save(toDocument(p, image));
                } else {
                    operations.delete(String.valueOf(change.productId()), ProductSearchDocument.class);
                }
            }
            operations.indexOps(IndexCoordinates.of(ALIAS)).refresh();
            clearCache();
            changes.forEach(outbox::acknowledge);
        }
    }

    @Transactional
    public int rebuildIndex() {
        if (!outbox.tryLock()) throw new com.gymstore.common.exception.ConflictException(
                "Đang đồng bộ tìm kiếm. Vui lòng thử lại sau.");
        return buildAndSwitch();
    }

    private int buildAndSwitch() {
        String name = "gymstore_products_v2_" + UUID.randomUUID().toString().replace("-", "");
        var target = IndexCoordinates.of(name);
        var index = operations.indexOps(target);
        var definition = operations.indexOps(ProductSearchDocument.class);
        boolean switched = false;
        boolean switchAttempted = false;
        try {
            index.create(definition.createSettings(), definition.createMapping());
            long after = 0;
            int count = 0;
            while (true) {
                List<Product> batch = productRepository.findSearchBatch(after, PageRequest.of(0, 250));
                if (batch.isEmpty()) break;
                List<Long> ids = batch.stream().map(Product::getId).toList();
                Map<Long, String> images = imageRepository.findPrimaryImagesByProductIdIn(ids).stream()
                        .collect(Collectors.toMap(ProductImageRepository.PrimaryImageProjection::getProductId,
                                ProductImageRepository.PrimaryImageProjection::getImageUrl, (a, b) -> a));
                operations.save(batch.stream().map(p -> toDocument(p, images.get(p.getId()))).toList(), target);
                count += batch.size();
                after = batch.get(batch.size() - 1).getId();
                entityManager.clear();
            }
            index.refresh();
            var aliases = new UpdateAliasesRequest.Builder();
            java.util.Set<String> previous = client.indices().existsAlias(e -> e.name(ALIAS)).value()
                    ? client.indices().getAlias(a -> a.name(ALIAS)).result().keySet() : java.util.Set.of();
            for (String old : previous) aliases.actions(a -> a.remove(r -> r.index(old).alias(ALIAS)));
            aliases.actions(a -> a.add(a1 -> a1.index(name).alias(ALIAS).isWriteIndex(true)));
            switchAttempted = true;
            client.indices().updateAliases(aliases.build());
            switched = true;
            clearCache();
            // Only retire indices managed by this service after the alias switch succeeds.
            for (String old : previous) {
                if (old.startsWith("gymstore_products_v2_")) {
                    try { operations.indexOps(IndexCoordinates.of(old)).delete(); }
                    catch (RuntimeException ignored) { /* safe to retain the old generation */ }
                }
            }
            return count;
        } catch (Exception ex) {
            // A timeout during alias publication is ambiguous: the server may have switched already.
            // Never delete that generation in this case.
            if (!switched && !switchAttempted) {
                try { index.delete(); } catch (RuntimeException ignored) { }
            }
            throw new IllegalStateException("Could not rebuild product search index", ex);
        }
    }

    private void clearCache() {
        var cache = cacheManager.getCache(RedisConfig.CACHE_PRODUCT_LIST);
        if (cache != null) cache.clear();
    }

    private ProductSearchDocument toDocument(Product product, String primaryImage) {
        String categoryName = product.getCategory() == null ? null : product.getCategory().getName();
        String brandName = product.getBrand() == null ? null : product.getBrand().getName();
        String searchable = normalize(String.join(" ",
                text(product.getName()), text(product.getDescription()), text(categoryName),
                text(brandName), text(product.getFlavor()), text(product.getWeights())));
        return new ProductSearchDocument(
                String.valueOf(product.getId()), product.getId(), product.getName(), product.getName(),
                product.getSlug(), searchable,
                product.getCategory() == null ? null : product.getCategory().getId(), categoryName,
                product.getBrand() == null ? null : product.getBrand().getId(), brandName,
                product.getPrice() == null ? null : product.getPrice().doubleValue(),
                product.getSalePrice() == null ? null : product.getSalePrice().doubleValue(),
                product.getFlavor(), primaryImage, product.getStatus().name());
    }

    private static String normalize(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .replace('đ', 'd')
                .replace('Đ', 'd')
                .toLowerCase(java.util.Locale.ROOT);
    }

    private static String text(String value) {
        return value == null ? "" : value;
    }
}
