package com.incidentintel.simulator;

import com.incidentintel.logs.LogEvent;
import com.incidentintel.logs.LogLevel;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * Builds fake but realistic {@link LogEvent}s. Pure Java (no Kafka, no Spring) so it's easy to test.
 *
 * <p>Reproducible: message content comes from a {@link Random} created with a fixed seed.
 * {@code eventId} and timestamp are NOT seeded: every event must stay unique, otherwise the
 * duplicate check (Day 3) would treat a re-run as duplicates.
 *
 * <p>Thread-safety: methods are {@code synchronized} because {@link Random}'s sequence is only
 * reproducible if calls happen one at a time.
 */
public class LogGenerator {

    static final List<String> SERVICES =
            List.of("payment-service", "order-service", "user-service", "inventory-service");

    private static final List<String> INFO_MESSAGES = List.of(
            "Request completed in {n} ms",
            "Order {id} created successfully",
            "User {id} logged in",
            "Cache refreshed with {n} entries",
            "Health check OK");

    private static final List<String> WARN_MESSAGES = List.of(
            "Slow response: {n} ms",
            "Retrying call to downstream service, attempt {n}",
            "Connection pool usage at {n}%");

    private final Random random;
    private final Clock clock;
    private final String environment;

    public LogGenerator(long seed, String environment, Clock clock) {
        this.random = new Random(seed);
        this.environment = environment;
        this.clock = clock;
    }

    /** {@code count} ERROR logs for one failure scenario (each with its own trace/correlation id). */
    public synchronized List<LogEvent> errorBurst(FailureScenario scenario, int count) {
        List<LogEvent> events = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            events.add(event(scenario.serviceName(), LogLevel.ERROR,
                    fill(scenario.messageTemplate()), scenario.exceptionType()));
        }
        return events;
    }

    /** {@code count} normal logs across all services: ~85% INFO, ~15% WARN, no errors. */
    public synchronized List<LogEvent> normalTraffic(int count) {
        List<LogEvent> events = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            String service = SERVICES.get(random.nextInt(SERVICES.size()));
            boolean warn = random.nextInt(100) < 15;
            String template = warn
                    ? WARN_MESSAGES.get(random.nextInt(WARN_MESSAGES.size()))
                    : INFO_MESSAGES.get(random.nextInt(INFO_MESSAGES.size()));
            events.add(event(service, warn ? LogLevel.WARN : LogLevel.INFO, fill(template), null));
        }
        return events;
    }

    private LogEvent event(String service, LogLevel level, String message, String exceptionType) {
        return new LogEvent(
                UUID.randomUUID(),
                Instant.now(clock),
                service,
                level,
                message,
                randomHex(8),                       // traceId
                "corr-" + (10000 + random.nextInt(90000)), // correlationId
                environment,
                exceptionType);
    }

    private String fill(String template) {
        return template
                .replace("{n}", String.valueOf(100 + random.nextInt(9900)))
                .replace("{id}", String.valueOf(10000 + random.nextInt(90000)));
    }

    private String randomHex(int bytes) {
        byte[] b = new byte[bytes];
        random.nextBytes(b);
        return HexFormat.of().formatHex(b);
    }
}
