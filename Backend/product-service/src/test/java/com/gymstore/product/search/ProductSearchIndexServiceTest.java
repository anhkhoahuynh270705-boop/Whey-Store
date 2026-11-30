package com.gymstore.product.search;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import com.gymstore.product.repository.ProductRepository;
import com.gymstore.product.repository.ProductImageRepository;
import org.junit.jupiter.api.Test;
import org.springframework.cache.CacheManager;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.IndexOperations;
import org.springframework.data.elasticsearch.core.mapping.IndexCoordinates;
import jakarta.persistence.EntityManager;
import java.util.List;
import static org.mockito.Mockito.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;

class ProductSearchIndexServiceTest {
    ElasticsearchOperations operations = mock(ElasticsearchOperations.class);
    ElasticsearchClient client = mock(ElasticsearchClient.class);
    ProductRepository products = mock(ProductRepository.class);
    ProductSearchOutbox outbox = mock(ProductSearchOutbox.class);
    IndexOperations index = mock(IndexOperations.class);
    ProductSearchIndexService service = new ProductSearchIndexService(operations, client, products,
            mock(ProductImageRepository.class), outbox, mock(CacheManager.class), mock(EntityManager.class));

    @Test void bulkFailureNeverSwitchesAliasOrDeletesLiveIndex() {
        when(outbox.tryLock()).thenReturn(true);
        when(operations.indexOps(any(IndexCoordinates.class))).thenReturn(index);
        when(operations.indexOps(ProductSearchDocument.class)).thenReturn(index);
        when(products.findSearchBatch(anyLong(), any())).thenThrow(new IllegalStateException("DB offline"));
        assertThatThrownBy(service::rebuildIndex).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(client);
        verify(operations, never()).indexOps(IndexCoordinates.of(ProductSearchIndexService.ALIAS));
    }

    @Test void deliveryFailureKeepsChangesUnacknowledged() {
        var change = new ProductSearchOutbox.Change(8, 1);
        when(outbox.tryLock()).thenReturn(true);
        when(outbox.pending()).thenReturn(List.of(change));
        when(operations.indexOps(any(IndexCoordinates.class))).thenReturn(index);
        when(index.exists()).thenReturn(true);
        when(products.findDetailById(8L)).thenReturn(java.util.Optional.empty());
        when(operations.delete("8", ProductSearchDocument.class)).thenThrow(new IllegalStateException("ES offline"));
        assertThatThrownBy(service::processPending).isInstanceOf(IllegalStateException.class);
        verify(outbox, never()).acknowledge(any());
    }

    @Test void anotherWorkerHoldingLockPreventsConcurrentIndexWrites() {
        when(outbox.tryLock()).thenReturn(false);
        service.processPending();
        verifyNoInteractions(operations, client, products);
    }

    @Test void ambiguousAliasTimeoutDoesNotDeletePossiblyLiveGeneration() throws Exception {
        when(outbox.tryLock()).thenReturn(true);
        when(operations.indexOps(any(IndexCoordinates.class))).thenReturn(index);
        when(operations.indexOps(ProductSearchDocument.class)).thenReturn(index);
        when(products.findSearchBatch(anyLong(), any())).thenReturn(List.of());
        var indices = mock(co.elastic.clients.elasticsearch.indices.ElasticsearchIndicesClient.class);
        when(client.indices()).thenReturn(indices);
        when(indices.existsAlias(any(java.util.function.Function.class)))
                .thenReturn(new co.elastic.clients.transport.endpoints.BooleanResponse(false));
        when(indices.updateAliases(any(co.elastic.clients.elasticsearch.indices.UpdateAliasesRequest.class)))
                .thenThrow(new java.io.IOException("response lost after alias switch"));
        assertThatThrownBy(service::rebuildIndex).isInstanceOf(IllegalStateException.class);
        verify(index, never()).delete();
    }
}
