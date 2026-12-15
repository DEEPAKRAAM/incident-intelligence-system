package com.incidentintel.logs;

import org.springframework.data.annotation.Id;
import org.springframework.data.elasticsearch.annotations.DateFormat;
import org.springframework.data.elasticsearch.annotations.Document;
import org.springframework.data.elasticsearch.annotations.Field;
import org.springframework.data.elasticsearch.annotations.FieldType;
import org.springframework.data.elasticsearch.annotations.InnerField;
import org.springframework.data.elasticsearch.annotations.MultiField;
import org.springframework.data.elasticsearch.annotations.Setting;
import org.springframework.data.elasticsearch.annotations.WriteTypeHint;

import java.time.Instant;

/**
 * How a log is stored in Elasticsearch (the index "mapping").
 *
 * <p>Field types matter:
 * <ul>
 *   <li><b>keyword</b>: stored as one exact value. Good for filters, sorting and aggregations
 *       ("serviceName = payment-service", "count per exceptionType").</li>
 *   <li><b>text</b>: split into words (analyzed) for full-text search ("timeout" finds "Payment gateway timeout").</li>
 *   <li><b>date</b>: enables time-range queries and time histograms.</li>
 * </ul>
 *
 * <p>Document id = {@code eventId}. Indexing the same event twice overwrites the same document,
 * so Kafka redeliveries never create duplicate logs in search results (idempotent indexing).
 *
 * <p>Note: Elasticsearch {@code date} keeps millisecond precision, so micro/nanoseconds are dropped.
 *
 * <p>Index name comes from {@code app.elasticsearch.index-name}. 1 shard, 0 replicas: we run a
 * single node, and a replica can't live on the same node as its primary (it would stay "yellow").
 */
@Document(indexName = "#{@environment.getProperty('app.elasticsearch.index-name', 'application-logs')}",
        writeTypeHint = WriteTypeHint.FALSE) // don't store a "_class" field with the Java class name
@Setting(shards = 1, replicas = 0)
public record LogDocument(
        @Id @Field(type = FieldType.Keyword) String eventId,
        @Field(type = FieldType.Date, format = DateFormat.strict_date_optional_time) Instant timestamp,
        @Field(type = FieldType.Keyword) String serviceName,
        @Field(type = FieldType.Keyword) String logLevel,
        @MultiField(
                mainField = @Field(type = FieldType.Text),
                otherFields = @InnerField(suffix = "keyword", type = FieldType.Keyword, ignoreAbove = 512))
        String message,
        @Field(type = FieldType.Keyword) String traceId,
        @Field(type = FieldType.Keyword) String correlationId,
        @Field(type = FieldType.Keyword) String environment,
        @Field(type = FieldType.Keyword) String exceptionType
) {

    public static LogDocument from(LogEvent e) {
        return new LogDocument(
                e.eventId().toString(), e.timestamp(), e.serviceName(), e.logLevel().name(),
                e.message(), e.traceId(), e.correlationId(), e.environment(), e.exceptionType());
    }
}
