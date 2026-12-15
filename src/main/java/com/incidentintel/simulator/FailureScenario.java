package com.incidentintel.simulator;

/**
 * The six failures we can simulate. Each one belongs to a service, has an exception type and a
 * message template. Placeholders: {n} = random number, {id} = random order/user id.
 *
 * <p>The numbers change on every log, on purpose: on Day 3 the incident detector must learn to
 * treat "timeout after 5000 ms for order 88123" and "... order 99001" as the SAME error.
 */
public enum FailureScenario {

    PAYMENT_GATEWAY_TIMEOUT(
            "payment-service",
            "java.net.SocketTimeoutException",
            "Payment gateway timeout after {n} ms for order {id}"),

    DATABASE_CONNECTION_FAILURE(
            "order-service",
            "java.sql.SQLTransientConnectionException",
            "HikariPool-1 - Connection is not available, request timed out after {n} ms"),

    NULL_POINTER(
            "user-service",
            "java.lang.NullPointerException",
            "Cannot invoke \"Address.getCity()\" because \"user.address\" is null for user {id}"),

    EXTERNAL_API_UNAVAILABLE(
            "order-service",
            "org.springframework.web.client.HttpServerErrorException$ServiceUnavailable",
            "503 Service Unavailable from shipping-api for order {id}"),

    KAFKA_CONSUMER_FAILURE(
            "inventory-service",
            "org.springframework.kafka.listener.ListenerExecutionFailedException",
            "Failed to process stock-update event at offset {n} for item {id}"),

    INVENTORY_TIMEOUT(
            "inventory-service",
            "java.util.concurrent.TimeoutException",
            "Inventory reservation timed out after {n} ms for item {id}"),
    CACHE_CONNECTION_FAILURE(
            "user-service",
            "io.lettuce.core.RedisConnectionException",
            "Cache connection failed after {n} ms");

    private final String serviceName;
    private final String exceptionType;
    private final String messageTemplate;

    FailureScenario(String serviceName, String exceptionType, String messageTemplate) {
        this.serviceName = serviceName;
        this.exceptionType = exceptionType;
        this.messageTemplate = messageTemplate;
    }

    public String serviceName() {
        return serviceName;
    }

    public String exceptionType() {
        return exceptionType;
    }

    public String messageTemplate() {
        return messageTemplate;
    }
}
