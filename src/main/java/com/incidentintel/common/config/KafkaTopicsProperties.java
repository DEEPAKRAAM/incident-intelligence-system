package com.incidentintel.common.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Topic settings read from application.yml (prefix {@code app.kafka}).
 * Keeping names in config (not hard-coded) lets the same JAR use different topics per environment.
 * {@code @Validated} makes the app fail fast at startup if a value is missing.
 */
@Validated
@ConfigurationProperties(prefix = "app.kafka")
public record KafkaTopicsProperties(
        @NotBlank String logsTopic,
        @NotBlank String deadLetterTopic,
        @Min(1) int partitions,
        @Min(1) short replicationFactor
) {
}
