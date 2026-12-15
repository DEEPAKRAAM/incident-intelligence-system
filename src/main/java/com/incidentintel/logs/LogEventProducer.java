package com.incidentintel.logs;

import com.incidentintel.common.config.KafkaTopicsProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

/**
 * Sends {@link LogEvent}s to the {@code application-logs} topic.
 *
 * <p>Key = {@code serviceName}. Kafka sends all messages with the same key to the same partition,
 * so logs of one service stay in order, while different services spread across partitions.
 *
 * <p>Sending is asynchronous: {@code send()} returns immediately with a {@link CompletableFuture}
 * that completes when the broker confirms (or fails).
 */
@Component
public class LogEventProducer {

    private static final Logger log = LoggerFactory.getLogger(LogEventProducer.class);

    private final KafkaTemplate<String, LogEvent> kafkaTemplate;
    private final String topic;

    // Constructor injection: Spring passes in the beans; fields can be final; easy to unit test.
    public LogEventProducer(KafkaTemplate<String, LogEvent> kafkaTemplate, KafkaTopicsProperties topics) {
        this.kafkaTemplate = kafkaTemplate;
        this.topic = topics.logsTopic();
    }

    public CompletableFuture<SendResult<String, LogEvent>> send(LogEvent event) {
        return kafkaTemplate.send(topic, event.serviceName(), event)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Failed to publish eventId={} service={}", event.eventId(), event.serviceName(), ex);
                    } else if (log.isDebugEnabled()) {
                        var meta = result.getRecordMetadata();
                        log.debug("Published eventId={} to {}-{} offset {}",
                                event.eventId(), meta.topic(), meta.partition(), meta.offset());
                    }
                });
    }
}
