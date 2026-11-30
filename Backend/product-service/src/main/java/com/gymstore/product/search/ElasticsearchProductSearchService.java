package com.gymstore.product.search;

import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.stereotype.Service;

import com.gymstore.product.dto.request.ProductFilter;
import com.gymstore.product.dto.response.ProductListItemDto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.text.Normalizer;

@Service
public class ElasticsearchProductSearchService {

    private final ElasticsearchOperations operations;

    public ElasticsearchProductSearchService(ElasticsearchOperations operations) {
        this.operations = operations;
    }

    public Page<ProductListItemDto> search(ProductFilter filter, Pageable pageable) {
        NativeQuery query = NativeQuery.builder()
                .withQuery(buildQuery(filter))
                .withPageable(toElasticsearchPageable(pageable))
                .withTrackTotalHits(true)
                .build();
        SearchHits<ProductSearchDocument> hits = operations.search(query, ProductSearchDocument.class);
        List<ProductListItemDto> products = hits.getSearchHits().stream()
                .map(hit -> toListItem(hit.getContent()))
                .toList();
        return new PageImpl<>(products, pageable, hits.getTotalHits());
    }

    private Query buildQuery(ProductFilter filter) {
        return Query.of(query -> query.bool(bool -> {
            if (hasText(filter.search())) {
                bool.must(clause -> clause.multiMatch(match -> match
                        .fields("name^5", "brandName^3", "categoryName^2", "searchText")
                        .type(co.elastic.clients.elasticsearch._types.query_dsl.TextQueryType.MostFields)
                        .query(normalize(filter.search()))
                        .minimumShouldMatch("75%")
                        .prefixLength(1)
                        .fuzziness("AUTO")));
            }
            if (filter.categoryId() != null) {
                bool.filter(clause -> clause.term(term -> term
                        .field("categoryId").value(FieldValue.of(filter.categoryId()))));
            }
            if (filter.brandId() != null) {
                bool.filter(clause -> clause.term(term -> term
                        .field("brandId").value(FieldValue.of(filter.brandId()))));
            }
            if (hasText(filter.flavor())) {
                bool.filter(clause -> clause.match(match -> match
                        .field("flavor").query(normalize(filter.flavor()))));
            }
            if (filter.status() != null) {
                bool.filter(clause -> clause.term(term -> term
                        .field("status").value(FieldValue.of(filter.status().name()))));
            } else if (!filter.includeInactive()) {
                bool.filter(clause -> clause.term(term -> term
                        .field("status").value(FieldValue.of("ACTIVE"))));
            }
            if (filter.minPrice() != null || filter.maxPrice() != null) {
                bool.filter(clause -> clause.range(number -> {
                    number.field("price");
                    if (filter.minPrice() != null) {
                        number.gte(co.elastic.clients.json.JsonData.of(filter.minPrice()));
                    }
                    if (filter.maxPrice() != null) {
                        number.lte(co.elastic.clients.json.JsonData.of(filter.maxPrice()));
                    }
                    return number;
                }));
            }
            return bool;
        }));
    }

    private Pageable toElasticsearchPageable(Pageable pageable) {
        List<Sort.Order> orders = pageable.getSort().stream()
                .map(order -> order.withProperty(sortField(order.getProperty())))
                .toList();
        Sort sort = orders.isEmpty()
                ? Sort.by(Sort.Order.desc("_score"), Sort.Order.desc("productId"))
                : Sort.by(orders);
        if (orders.stream().noneMatch(order -> order.getProperty().equals("productId"))) {
            sort = sort.and(Sort.by(Sort.Order.desc("productId")));
        }
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort);
    }

    private String sortField(String field) {
        return switch (field) {
            case "_score" -> "_score";
            case "id", "productId" -> "productId";
            case "name" -> "nameSort";
            case "price" -> "price";
            default -> "productId";
        };
    }

    private ProductListItemDto toListItem(ProductSearchDocument document) {
        return new ProductListItemDto(
                document.getProductId(), document.getName(), document.getSlug(),
                money(document.getPrice()), money(document.getSalePrice()),
                document.getBrandName(), document.getCategoryName(),
                document.getPrimaryImage(), document.getStatus());
    }

    private BigDecimal money(Double value) {
        return value == null ? null : BigDecimal.valueOf(value).stripTrailingZeros();
    }

    private String normalize(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .replace('đ', 'd')
                .replace('Đ', 'd')
                .toLowerCase(Locale.ROOT);
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
