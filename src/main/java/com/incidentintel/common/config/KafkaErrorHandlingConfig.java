package com.incidentintel.common.config;

import com.incidentintel.logs.InvalidLogEventException;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.ByteArraySerializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.kafka.autoconfigure.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * What happens when processing a Kafka record fails.
 *
 * <pre>
 * record fails ──► retry after 1 s ──► retry after 1 s ──► still failing? ──► publish to DLT, commit, move on
 *                (transient errors, e.g. Elasticsearch briefly down, usually succeed on retry)
 *
 * bad JSON / invalid LogEvent ──► NO retries (retrying can't fix bad data) ──► straight to DLT
 * </pre>
 *
 * Spring Boot automatically plugs a {@link CommonErrorHandler} bean into every {@code @KafkaListener}.
 */
@Configuration
public class KafkaErrorHandlingConfig {

    private static final Logger log = LoggerFactory.getLogger(KafkaErrorHandlingConfig.class);

    private static final long RETRY_INTERVAL_MS = 1_000;
    private static final long MAX_RETRIES = 2; // 1 first attempt + 2 retries = 3 attempts

    @Bean
    public CommonErrorHandler kafkaErrorHandler(KafkaTemplate<String, ?> jsonTemplate,
                                                KafkaProperties kafkaProperties,
                                                KafkaTopicsProperties topics) {
        // Records that failed deserialization still hold their raw byte[] value -> publish those bytes as-is.
        // Everything else (a LogEvent that failed processing) -> publish as JSON.
        Map<Class<?>, KafkaOperations<?, ?>> templates = new LinkedHashMap<>();
        templates.put(byte[].class, rawBytesTemplate(kafkaProperties));
        templates.put(Object.class, jsonTemplate);

        // Same partition number in the DLT as in the original topic (both have the same partition count).
        var recoverer = new DeadLetterPublishingRecoverer(templates,
                (record, ex) -> new TopicPartition(topics.deadLetterTopic(), record.partition()));

        var handler = new DefaultErrorHandler(recoverer, new FixedBackOff(RETRY_INTERVAL_MS, MAX_RETRIES));
        handler.addNotRetryableExceptions(InvalidLogEventException.class); // bad data: skip retries
        handler.setRetryListeners((record, ex, attempt) ->
                log.warn("Processing failed (attempt {}) for {}-{}@{}: {}",
                        attempt, record.topic(), record.partition(), record.offset(), ex.getMessage()));
        return handler;
    }

    private KafkaTemplate<String, byte[]> rawBytesTemplate(KafkaProperties kafkaProperties) {
        Map<String, Object> props = kafkaProperties.buildProducerProperties();
        var factory = new DefaultKafkaProducerFactory<String, byte[]>(props);
        factory.setValueSerializer(new ByteArraySerializer());
        return new KafkaTemplate<>(factory);
    }
}
