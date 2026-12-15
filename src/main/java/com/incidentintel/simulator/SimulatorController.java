package com.incidentintel.simulator;

import com.incidentintel.logs.LogEvent;
import com.incidentintel.logs.LogEventProducer;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Developer-only endpoints that publish simulated logs to Kafka.
 * Exists only when {@code app.simulator.enabled=true} (local profile); on EC2 the bean isn't created,
 * so these URLs return 404.
 *
 * <p>{@code @Min/@Max} on parameters are checked by Spring MVC's built-in method validation;
 * a bad value returns 400 Bad Request (problem+json), not 500.
 */
@RestController
@RequestMapping("/api/simulator")
@ConditionalOnProperty(prefix = "app.simulator", name = "enabled", havingValue = "true")
public class SimulatorController {

    private final LogGenerator generator;
    private final LogEventProducer producer;

    public SimulatorController(LogGenerator generator, LogEventProducer producer) {
        this.generator = generator;
        this.producer = producer;
    }

    /** Example: POST /api/simulator/scenarios/PAYMENT_GATEWAY_TIMEOUT?count=15 */
    @PostMapping("/scenarios/{scenario}")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public PublishResult errorBurst(@PathVariable FailureScenario scenario,
                                    @RequestParam(defaultValue = "15") @Min(1) @Max(1000) int count) {
        return publish(generator.errorBurst(scenario, count), scenario.name());
    }

    /** Example: POST /api/simulator/traffic?count=50 */
    @PostMapping("/traffic")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public PublishResult normalTraffic(@RequestParam(defaultValue = "50") @Min(1) @Max(1000) int count) {
        return publish(generator.normalTraffic(count), "NORMAL_TRAFFIC");
    }

    /** Sends all events, then waits (max 10 s) for Kafka to confirm them, so the caller knows they landed. */
    private PublishResult publish(List<LogEvent> events, String label) {
        CompletableFuture<?>[] futures = events.stream()
                .map(producer::send)
                .toArray(CompletableFuture[]::new);
        CompletableFuture.allOf(futures).orTimeout(10, TimeUnit.SECONDS).join();
        return new PublishResult(label, events.size(), events.getFirst().serviceName());
    }

    public record PublishResult(String scenario, int published, String exampleService) {
    }
}
