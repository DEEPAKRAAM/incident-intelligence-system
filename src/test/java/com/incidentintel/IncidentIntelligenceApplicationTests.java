package com.incidentintel;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Checks that the whole Spring context starts (all beans wire together).
 * Kafka listeners are NOT started and Elasticsearch is switched off here, so running tests
 * never consumes real messages, moves real offsets, or creates indexes.
 */
@SpringBootTest(properties = {
		"spring.kafka.listener.auto-startup=false",
		"app.elasticsearch.enabled=false",
		"spring.data.elasticsearch.repositories.enabled=false"
})
class IncidentIntelligenceApplicationTests {

	@Test
	void contextLoads() {
	}

}
