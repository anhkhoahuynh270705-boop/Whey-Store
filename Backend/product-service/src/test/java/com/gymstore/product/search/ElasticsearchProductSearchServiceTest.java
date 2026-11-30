package com.gymstore.product.search;

import com.gymstore.product.dto.request.ProductFilter;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import java.math.BigDecimal;
import java.util.List;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.assertj.core.api.Assertions.*;

class ElasticsearchProductSearchServiceTest {
    @Test void defaultsToRelevanceWithExactTotalsAndPriceFilters() {
        var operations = mock(ElasticsearchOperations.class);
        SearchHits<ProductSearchDocument> hits = mock(SearchHits.class);
        when(hits.getSearchHits()).thenReturn(List.of());
        when(operations.search(any(org.springframework.data.elasticsearch.core.query.Query.class), eq(ProductSearchDocument.class)))
                .thenReturn(hits);
        var filter = new ProductFilter("Đạm sữa", null, null, null, new BigDecimal("100"), new BigDecimal("200"), null, false);
        new ElasticsearchProductSearchService(operations).search(filter, PageRequest.of(0, 12));
        var capture = ArgumentCaptor.forClass(org.springframework.data.elasticsearch.core.query.Query.class);
        verify(operations).search(capture.capture(), eq(ProductSearchDocument.class));
        var query = (NativeQuery) capture.getValue();
        assertThat(query.getTrackTotalHits()).isTrue();
        assertThat(query.getPageable().getSort().getOrderFor("_score").getDirection()).isEqualTo(Sort.Direction.DESC);
        assertThat(query.getQuery().bool().must().get(0).multiMatch().query()).isEqualTo("dam sua");
        assertThat(query.getQuery().bool().filter()).hasSize(2);
    }
}
