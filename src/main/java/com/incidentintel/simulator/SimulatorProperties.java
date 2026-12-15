package com.incidentintel.simulator;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Settings under {@code app.simulator}.
 *
 * @param enabled     turns the simulator endpoints on (local profile) or off (ec2 profile)
 * @param seed        same seed = same sequence of generated messages after a restart (reproducible tests)
 * @param environment value written into every log's {@code environment} field
 */
@Validated
@ConfigurationProperties(prefix = "app.simulator")
public record SimulatorProperties(
        boolean enabled,
        long seed,
        @NotBlank String environment
) {
}
