package com.incidentintel.logs;

/**
 * One row of the "top recurring errors" aggregation: how many ERROR logs share this
 * service + exception type in the chosen time window.
 */
public record RecurringError(
        String serviceName,
        String exceptionType,
        long count
) {
}
