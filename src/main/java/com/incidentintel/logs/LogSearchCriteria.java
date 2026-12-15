package com.incidentintel.logs;

import java.time.Instant;

/**
 * Filters for a log search. Every field is optional; null = "don't filter on this".
 * Filters are combined with AND.
 */
public record LogSearchCriteria(
        String serviceName,
        LogLevel logLevel,
        Instant from,
        Instant to,
        String correlationId,
        String exceptionType
) {
}
