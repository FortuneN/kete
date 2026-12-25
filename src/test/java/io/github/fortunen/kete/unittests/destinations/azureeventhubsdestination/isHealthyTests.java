package io.github.fortunen.kete.unittests.destinations.azureeventhubsdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import org.junit.jupiter.api.Test;

import com.azure.messaging.eventhubs.EventHubProducerClient;

import io.github.fortunen.kete.destinations.azureeventhubs.AzureEventHubsDestination;

public class isHealthyTests {

	@Test
	public void shouldBeHealthyWithoutAskingTheClient() {

		// arrange

		var producerClient = mock(EventHubProducerClient.class);
		var destination = new AzureEventHubsDestination();
		destination.setProducerClient(producerClient);

		// act

		var healthy = destination.isHealthy();

		// assert

		assertThat(healthy).isTrue();
		verifyNoInteractions(producerClient);
	}
}
