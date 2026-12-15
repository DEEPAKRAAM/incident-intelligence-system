package com.incidentintel.logs;

import org.junit.jupiter.api.Test;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class LogSearchServiceTest {

    private final LogSearchService service = new LogSearchService(mock(ElasticsearchOperations.class));

    @Test
    void onlyGivenFiltersBecomeTermFilters() {
        var criteria = new LogSearchCriteria("payment-service", LogLevel.ERROR, null, null, null, null);

        var bool = LogSearchService.buildQuery(criteria).bool();

        assertThat(bool.filter()).hasSize(2);
        assertThat(bool.filter()).extracting(q -> q.term().field()).containsExactly("serviceName", "logLevel");
        assertThat(bool.must()).isEmpty(); // filters only: no scoring
    }

    @Test
    void timeRangeBecomesDateRangeFilter() {
        var criteria = new LogSearchCriteria(null, null,
                Instant.parse("2026-12-15T00:00:00Z"), Instant.parse("2026-12-15T01:00:00Z"), null, null);

        var range = LogSearchService.buildQuery(criteria).bool().filter().getFirst().range().date();

        assertThat(range.field()).isEqualTo("timestamp");
        assertThat(range.gte()).isEqualTo("2026-12-15T00:00:00Z");
        assertThat(range.lte()).isEqualTo("2026-12-15T01:00:00Z");
    }

    @Test
    void rejectsBadPagingAndBackwardsTimeRange() {
        var any = new LogSearchCriteria(null, null, null, null, null, null);
        assertThatThrownBy(() -> service.search(any, 0, 101)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.search(any, -1, 20)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.search(any, 500, 100)).isInstanceOf(IllegalArgumentException.class);

        var backwards = new LogSearchCriteria(null, null,
                Instant.parse("2026-12-15T02:00:00Z"), Instant.parse("2026-12-15T01:00:00Z"), null, null);
        assertThatThrownBy(() -> service.search(backwards, 0, 20))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("from");
    }
}
