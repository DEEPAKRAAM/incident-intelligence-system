package com.incidentintel.simulator;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Creates the {@link LogGenerator} bean, only when the simulator is enabled.
 * LogGenerator itself has no Spring annotations, so it stays a plain, easily tested class.
 */
@Configuration
@ConditionalOnProperty(prefix = "app.simulator", name = "enabled", havingValue = "true")
public class SimulatorConfig {

    @Bean
    public LogGenerator logGenerator(SimulatorProperties props) {
        return new LogGenerator(props.seed(), props.environment(), Clock.systemUTC());
    }
}
