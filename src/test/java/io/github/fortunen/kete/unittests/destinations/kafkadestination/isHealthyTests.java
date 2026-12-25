package io.github.fortunen.kete.unittests.destinations.kafkadestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import org.apache.kafka.clients.producer.KafkaProducer;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.destinations.kafka.KafkaDestination;

@SuppressWarnings("unchecked")
public class isHealthyTests {

	@Test
	public void shouldBeHealthyWithoutAskingTheClient() {

		// arrange

		var producer = mock(KafkaProducer.class);
		var destination = new KafkaDestination();
		destination.setProducer(producer);

		// act

		var healthy = destination.isHealthy();

		// assert

		assertThat(healthy).isTrue();
		verifyNoInteractions(producer);
	}
}
