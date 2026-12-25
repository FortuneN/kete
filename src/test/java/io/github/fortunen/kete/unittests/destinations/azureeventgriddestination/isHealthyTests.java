package io.github.fortunen.kete.unittests.destinations.azureeventgriddestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import org.junit.jupiter.api.Test;

import com.azure.messaging.eventgrid.EventGridPublisherClient;

import io.github.fortunen.kete.destinations.azureeventgrid.AzureEventGridDestination;

@SuppressWarnings("unchecked")
public class isHealthyTests {

	@Test
	public void shouldBeHealthyWithoutAskingTheClient() {

		// arrange

		var publisherClient = mock(EventGridPublisherClient.class);
		var destination = new AzureEventGridDestination();
		destination.setPublisherClient(publisherClient);

		// act

		var healthy = destination.isHealthy();

		// assert

		assertThat(healthy).isTrue();
		verifyNoInteractions(publisherClient);
	}
}
