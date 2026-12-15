package com.incidentintel.logs;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Writes one log into Elasticsearch.
 *
 * <p>Only exists when {@code app.elasticsearch.enabled=true}. On EC2 (no Elasticsearch) the bean
 * isn't created and ingestion simply skips this step.
 *
 * <p>If Elasticsearch is down, {@code save} throws. The exception travels up to the Kafka listener,
 * so the Kafka error handler retries the record and finally parks it in the DLT. Nothing is lost:
 * DLT records can be replayed once Elasticsearch is back.
 */
@Component
@ConditionalOnProperty(prefix = "app.elasticsearch", name = "enabled", havingValue = "true")
public class LogIndexer {

    private static final Logger log = LoggerFactory.getLogger(LogIndexer.class);

    private final LogDocumentRepository repository;

    public LogIndexer(LogDocumentRepository repository) {
        this.repository = repository;
    }

    public void index(LogEvent event) {
        repository.save(LogDocument.from(event));
        log.debug("Indexed eventId={} into Elasticsearch", event.eventId());
    }
}
