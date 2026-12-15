package com.incidentintel.logs;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LogIngestionServiceTest {

    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private final LogIndexer indexer = mock(LogIndexer.class);
    private final LogIngestionService service = serviceWith(indexer);

    @SuppressWarnings("unchecked")
    private LogIngestionService serviceWith(LogIndexer logIndexer) {
        ObjectProvider<LogIndexer> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(logIndexer);
        return new LogIngestionService(Validation.buildDefaultValidatorFactory().getValidator(), meters, provider);
    }

    @Test
    void validEventIsCountedByServiceAndLevel() {
        service.process(event("payment-service"));

        assertThat(meters.counter("logs.ingested", "service", "payment-service", "level", "ERROR").count())
                .isEqualTo(1.0);
    }

    @Test
    void validEventIsIndexed() {
        var event = event("order-service");

        service.process(event);

        verify(indexer).index(event);
    }

    @Test
    void worksWithoutElasticsearch() {
        var noEsService = serviceWith(null); // like the ec2 profile

        noEsService.process(event("order-service"));

        assertThat(meters.counter("logs.ingested", "service", "order-service", "level", "ERROR").count())
                .isEqualTo(1.0);
    }

    @Test
    void missingServiceNameIsRejectedAsNotRetryable() {
        assertThatThrownBy(() -> service.process(event(null)))
                .isInstanceOf(InvalidLogEventException.class)
                .hasMessageContaining("serviceName");
        verify(indexer, never()).index(any());
    }

    @Test
    void nullEventIsRejected() {
        assertThatThrownBy(() -> service.process(null)).isInstanceOf(InvalidLogEventException.class);
    }

    private static LogEvent event(String service) {
        return new LogEvent(UUID.randomUUID(), Instant.now(), service, LogLevel.ERROR,
                "Payment gateway timeout", "t1", "c1", "local", "java.net.SocketTimeoutException");
    }
}
