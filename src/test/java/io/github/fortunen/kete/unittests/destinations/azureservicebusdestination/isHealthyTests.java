package io.github.fortunen.kete.unittests.destinations.azureservicebusdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import org.junit.jupiter.api.Test;

import com.azure.messaging.servicebus.ServiceBusSenderClient;

import io.github.fortunen.kete.destinations.azureservicebus.AzureServiceBusDestination;

public class isHealthyTests {

	@Test
	public void shouldBeHealthyWithoutAskingTheClient() {

		// arrange

		var senderClient = mock(ServiceBusSenderClient.class);
		var destination = new AzureServiceBusDestination();
		destination.setSenderClient(senderClient);

		// act

		var healthy = destination.isHealthy();

		// assert

		assertThat(healthy).isTrue();
		verifyNoInteractions(senderClient);
	}
}
