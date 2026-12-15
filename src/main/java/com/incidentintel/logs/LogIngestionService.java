package com.incidentintel.logs;

import io.micrometer.core.instrument.MeterRegistry;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.Set;
import java.util.stream.Collectors;

/**
 * The single entry point for processing one log event, whatever its source.
 * Today: Kafka consumer. Later: HTTP ingest on EC2 (same code path, same rules).
 *
 * <p>Pipeline (grows day by day):
 * <ol>
 *   <li>Validate the event (Day 1)</li>
 *   <li>Count it in metrics (Day 1)</li>
 *   <li>Index into Elasticsearch, if enabled (Day 2)</li>
 *   <li>Feed ERROR events to incident detection (Day 3)</li>
 * </ol>
 */
@Service
public class LogIngestionService {

    private static final Logger log = LoggerFactory.getLogger(LogIngestionService.class);

    private final Validator validator;
    private final MeterRegistry meterRegistry;
    private final LogIndexer logIndexer; // null when app.elasticsearch.enabled=false (e.g. on EC2)

    // ObjectProvider = "inject it if such a bean exists, otherwise give me null" (an optional dependency).
    public LogIngestionService(Validator validator, MeterRegistry meterRegistry,
                               ObjectProvider<LogIndexer> logIndexer) {
        this.validator = validator;
        this.meterRegistry = meterRegistry;
        this.logIndexer = logIndexer.getIfAvailable();
    }

    public void process(LogEvent event) {
        validate(event);

        if (logIndexer != null) {
            logIndexer.index(event);
        }

        // Metric "logs.ingested", tagged by service and level -> lets us see throughput per service.
        meterRegistry.counter("logs.ingested",
                "service", event.serviceName(),
                "level", event.logLevel().name()).increment();

        log.debug("Ingested {} {} eventId={}: {}",
                event.serviceName(), event.logLevel(), event.eventId(), event.message());
    }

    private void validate(LogEvent event) {
        if (event == null) {
            throw new InvalidLogEventException("Log event is null");
        }
        Set<ConstraintViolation<LogEvent>> violations = validator.validate(event);
        if (!violations.isEmpty()) {
            String reasons = violations.stream()
                    .map(v -> v.getPropertyPath() + " " + v.getMessage())
                    .sorted()
                    .collect(Collectors.joining(", "));
            throw new InvalidLogEventException("Invalid log event: " + reasons);
        }
    }
}
