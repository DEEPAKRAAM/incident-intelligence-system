package com.incidentintel.logs;

import co.elastic.clients.elasticsearch._types.aggregations.Aggregation;
import co.elastic.clients.elasticsearch._types.aggregations.StringTermsBucket;
import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import com.incidentintel.common.api.PageResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.elasticsearch.client.elc.ElasticsearchAggregations;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Read-only queries over the log index.
 *
 * <p>All conditions go into a bool query's <b>filter</b> clause (not "must"): filters only answer
 * yes/no, skip relevance scoring, and can be cached by Elasticsearch, so they're faster.
 * Our filters are exact matches on {@code keyword} fields plus a {@code date} range.
 */
@Service
@ConditionalOnProperty(prefix = "app.elasticsearch", name = "enabled", havingValue = "true")
public class LogSearchService {

    static final int MAX_PAGE_SIZE = 100;
    static final int MAX_RESULT_WINDOW = 10_000; // Elasticsearch's default limit for from + size

    private final ElasticsearchOperations operations;
    private final Clock clock;

    // Two constructors -> @Autowired tells Spring which one to use. The other one is for tests (fixed clock).
    @Autowired
    public LogSearchService(ElasticsearchOperations operations) {
        this(operations, Clock.systemUTC());
    }

    LogSearchService(ElasticsearchOperations operations, Clock clock) {
        this.operations = operations;
        this.clock = clock;
    }

    /** Newest logs first, paginated. */
    public PageResponse<LogDocument> search(LogSearchCriteria criteria, int page, int size) {
        validatePaging(page, size);
        if (criteria.from() != null && criteria.to() != null && criteria.from().isAfter(criteria.to())) {
            throw new IllegalArgumentException("'from' must be before 'to'");
        }

        NativeQuery query = NativeQuery.builder()
                .withQuery(buildQuery(criteria))
                .withPageable(PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "timestamp")))
                .withTrackTotalHits(true) // exact total count (otherwise capped at 10,000)
                .build();

        SearchHits<LogDocument> hits = operations.search(query, LogDocument.class);
        List<LogDocument> content = hits.getSearchHits().stream().map(SearchHit::getContent).toList();
        return PageResponse.of(content, page, size, hits.getTotalHits());
    }

    /**
     * Top recurring errors in the last {@code window}: ERROR logs grouped by exceptionType, then by service.
     * Uses a terms aggregation, so Elasticsearch does the counting: no documents are returned (size 0).
     */
    public List<RecurringError> topRecurringErrors(String serviceName, Duration window, int limit) {
        Instant to = Instant.now(clock);
        var criteria = new LogSearchCriteria(serviceName, LogLevel.ERROR, to.minus(window), to, null, null);

        NativeQuery query = NativeQuery.builder()
                .withQuery(buildQuery(criteria))
                .withMaxResults(0) // we only want the counts, not the logs
                .withAggregation("by_exception", Aggregation.of(a -> a
                        .terms(t -> t.field("exceptionType").size(limit))
                        .aggregations("by_service", Aggregation.of(s -> s
                                .terms(t -> t.field("serviceName").size(10))))))
                .build();

        SearchHits<LogDocument> hits = operations.search(query, LogDocument.class);
        List<RecurringError> result = new ArrayList<>();
        if (!(hits.getAggregations() instanceof ElasticsearchAggregations aggs) || aggs.get("by_exception") == null) {
            return result;
        }
        for (StringTermsBucket exceptionBucket :
                aggs.get("by_exception").aggregation().getAggregate().sterms().buckets().array()) {
            String exceptionType = exceptionBucket.key().stringValue();
            for (StringTermsBucket serviceBucket :
                    exceptionBucket.aggregations().get("by_service").sterms().buckets().array()) {
                result.add(new RecurringError(serviceBucket.key().stringValue(), exceptionType, serviceBucket.docCount()));
            }
        }
        result.sort((a, b) -> Long.compare(b.count(), a.count()));
        return result.size() > limit ? result.subList(0, limit) : result;
    }

    /** Turns the criteria into: bool { filter: [ term..., range... ] }. Null fields are skipped. */
    static Query buildQuery(LogSearchCriteria c) {
        BoolQuery.Builder bool = new BoolQuery.Builder();
        addTerm(bool, "serviceName", c.serviceName());
        addTerm(bool, "logLevel", c.logLevel() == null ? null : c.logLevel().name());
        addTerm(bool, "correlationId", c.correlationId());
        addTerm(bool, "exceptionType", c.exceptionType());
        if (c.from() != null || c.to() != null) {
            bool.filter(f -> f.range(r -> r.date(d -> {
                d.field("timestamp");
                if (c.from() != null) d.gte(c.from().toString());
                if (c.to() != null) d.lte(c.to().toString());
                return d;
            })));
        }
        return Query.of(q -> q.bool(bool.build()));
    }

    private static void addTerm(BoolQuery.Builder bool, String field, String value) {
        if (value != null && !value.isBlank()) {
            bool.filter(f -> f.term(t -> t.field(field).value(value)));
        }
    }

    private static void validatePaging(int page, int size) {
        if (page < 0) {
            throw new IllegalArgumentException("page must be >= 0");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("size must be between 1 and " + MAX_PAGE_SIZE);
        }
        if ((long) (page + 1) * size > MAX_RESULT_WINDOW) {
            throw new IllegalArgumentException("page * size must not exceed " + MAX_RESULT_WINDOW + "; narrow the filters instead");
        }
    }
}
