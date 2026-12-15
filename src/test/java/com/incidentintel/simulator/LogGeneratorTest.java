package com.incidentintel.simulator;

import com.incidentintel.logs.LogEvent;
import com.incidentintel.logs.LogLevel;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;

class LogGeneratorTest {

    private static final Clock FIXED = Clock.fixed(Instant.parse("2026-12-15T10:00:00Z"), ZoneOffset.UTC);

    @Test
    void errorBurstProducesErrorsForTheScenarioService() {
        var generator = new LogGenerator(42, "local", FIXED);

        var events = generator.errorBurst(FailureScenario.PAYMENT_GATEWAY_TIMEOUT, 15);

        assertThat(events).hasSize(15).allSatisfy(e -> {
            assertThat(e.serviceName()).isEqualTo("payment-service");
            assertThat(e.logLevel()).isEqualTo(LogLevel.ERROR);
            assertThat(e.exceptionType()).isEqualTo("java.net.SocketTimeoutException");
            assertThat(e.message()).startsWith("Payment gateway timeout after").doesNotContain("{");
            assertThat(e.environment()).isEqualTo("local");
        });
    }

    @Test
    void sameSeedGivesSameMessagesButUniqueEventIds() {
        var first = new LogGenerator(42, "local", FIXED).errorBurst(FailureScenario.INVENTORY_TIMEOUT, 5);
        var second = new LogGenerator(42, "local", FIXED).errorBurst(FailureScenario.INVENTORY_TIMEOUT, 5);

        assertThat(first).extracting(LogEvent::message)
                .containsExactlyElementsOf(second.stream().map(LogEvent::message).toList());

        var ids = new HashSet<>();
        first.forEach(e -> ids.add(e.eventId()));
        second.forEach(e -> ids.add(e.eventId()));
        assertThat(ids).hasSize(10); // every event unique, even across runs
    }

    @Test
    void normalTrafficHasNoErrors() {
        var events = new LogGenerator(7, "local", FIXED).normalTraffic(200);

        assertThat(events).hasSize(200)
                .allSatisfy(e -> assertThat(e.logLevel()).isNotEqualTo(LogLevel.ERROR))
                .allSatisfy(e -> assertThat(LogGenerator.SERVICES).contains(e.serviceName()));
    }
}
