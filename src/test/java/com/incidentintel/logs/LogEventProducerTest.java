package com.incidentintel.logs;

import com.incidentintel.common.config.KafkaTopicsProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pure unit test: no Kafka, no Spring context. Mockito replaces KafkaTemplate with a fake,
 * so we only check OUR logic: right topic, right key, same event.
 */
@ExtendWith(MockitoExtension.class)
class LogEventProducerTest {

    @Mock
    private KafkaTemplate<String, LogEvent> kafkaTemplate;

    private LogEventProducer producer;

    @BeforeEach
    void setUp() {
        var topics = new KafkaTopicsProperties("application-logs", "application-logs-dlt", 3, (short) 1);
        producer = new LogEventProducer(kafkaTemplate, topics);
    }

    @Test
    void sendsToLogsTopicWithServiceNameAsKey() {
        var event = new LogEvent(UUID.randomUUID(), Instant.now(), "payment-service", LogLevel.ERROR,
                "Payment gateway timeout", "trace-1", "corr-1", "local", "java.net.SocketTimeoutException");
        CompletableFuture<SendResult<String, LogEvent>> future = new CompletableFuture<>();
        when(kafkaTemplate.send("application-logs", "payment-service", event)).thenReturn(future);

        var returned = producer.send(event);

        verify(kafkaTemplate).send("application-logs", "payment-service", event);
        assertThat(returned).isNotNull();
    }
}
