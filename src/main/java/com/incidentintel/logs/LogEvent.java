package com.incidentintel.logs;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

/**
 * One application log line, as it travels through Kafka (JSON) and the rest of the system.
 *
 * <p>A Java {@code record} is immutable: once created it can't change, which makes it safe to
 * share between threads (Kafka consumer threads, async AI tasks).
 *
 * @param eventId       unique id of this log event. Lets us detect duplicates, because Kafka
 *                      delivers "at least once" (the same message can arrive twice).
 * @param timestamp     when the log was written (UTC)
 * @param serviceName   which service wrote it, e.g. payment-service. Also used as the Kafka key.
 * @param logLevel      INFO, WARN or ERROR
 * @param message       the log text
 * @param traceId       id of one request's path through services (distributed tracing)
 * @param correlationId id that ties together all logs of one business operation (e.g. one order)
 * @param environment   where it ran, e.g. local or ec2
 * @param exceptionType fully-qualified exception class for errors, null otherwise
 */
public record LogEvent(
        @NotNull UUID eventId,
        @NotNull Instant timestamp,
        @NotBlank @Size(max = 100) String serviceName,
        @NotNull LogLevel logLevel,
        @NotBlank @Size(max = 4000) String message,
        @Size(max = 100) String traceId,
        @Size(max = 100) String correlationId,
        @NotBlank @Size(max = 50) String environment,
        @Size(max = 300) String exceptionType
) {

    @JsonIgnore // helper only: without this, Jackson would add "error": true/false to the JSON
    public boolean isError() {
        return logLevel == LogLevel.ERROR;
    }
}
