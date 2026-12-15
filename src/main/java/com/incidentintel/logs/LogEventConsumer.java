package com.incidentintel.logs;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Reads log events from {@code application-logs}.
 *
 * <p>How it runs: Spring starts 3 listener threads (concurrency = 3) in consumer group
 * {@code incident-intel-processor}. Kafka assigns each thread one of the 3 partitions.
 * Each thread polls records, calls this method once per record, and commits the offset
 * only after the method returns normally (ack-mode = record).
 *
 * <p>If this method throws, the error handler (KafkaErrorHandlingConfig) retries, then sends the record to the DLT.
 * Because offsets are committed after processing, a crash can replay a record:
 * that's at-least-once delivery, and why every event has an {@code eventId}.
 */
@Component
public class LogEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(LogEventConsumer.class);

    private final LogIngestionService ingestionService;

    public LogEventConsumer(LogIngestionService ingestionService) {
        this.ingestionService = ingestionService;
    }

    @KafkaListener(topics = "${app.kafka.logs-topic}")
    public void onMessage(ConsumerRecord<String, LogEvent> record) {
        log.debug("Received key={} from {}-{} offset {}",
                record.key(), record.topic(), record.partition(), record.offset());
        ingestionService.process(record.value());
    }
}
