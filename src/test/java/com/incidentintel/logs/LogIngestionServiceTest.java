package com.incidentintel.logs;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LogIngestionServiceTest {

    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private final LogIngestionService service =
            new LogIngestionService(Validation.buildDefaultValidatorFactory().getValidator(), meters);

    @Test
    void validEventIsCountedByServiceAndLevel() {
        service.process(event("payment-service"));

        assertThat(meters.counter("logs.ingested", "service", "payment-service", "level", "ERROR").count())
                .isEqualTo(1.0);
    }

    @Test
    void missingServiceNameIsRejectedAsNotRetryable() {
        assertThatThrownBy(() -> service.process(event(null)))
                .isInstanceOf(InvalidLogEventException.class)
                .hasMessageContaining("serviceName");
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
