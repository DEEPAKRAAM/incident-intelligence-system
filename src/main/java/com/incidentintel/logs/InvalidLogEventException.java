package com.incidentintel.logs;

/**
 * Thrown when a log event is structurally valid JSON but breaks our rules (e.g. missing serviceName).
 * Marked "not retryable" in the Kafka error handler: retrying bad data would never succeed.
 */
public class InvalidLogEventException extends RuntimeException {

    public InvalidLogEventException(String message) {
        super(message);
    }
}
