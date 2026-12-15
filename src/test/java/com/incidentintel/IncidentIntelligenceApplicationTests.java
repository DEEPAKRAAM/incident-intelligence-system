package com.incidentintel;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Checks that the whole Spring context starts (all beans wire together).
 * Kafka listeners are NOT started here, so running tests never consumes real messages
 * or moves the real consumer group's offsets.
 */
@SpringBootTest(properties = "spring.kafka.listener.auto-startup=false")
class IncidentIntelligenceApplicationTests {

	@Test
	void contextLoads() {
	}

}
