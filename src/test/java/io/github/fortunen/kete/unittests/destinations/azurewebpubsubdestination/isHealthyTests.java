package io.github.fortunen.kete.unittests.destinations.azurewebpubsubdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import org.junit.jupiter.api.Test;

import com.azure.messaging.webpubsub.WebPubSubServiceClient;

import io.github.fortunen.kete.destinations.azurewebpubsub.AzureWebPubSubDestination;

public class isHealthyTests {

	@Test
	public void shouldBeHealthyWithoutAskingTheClient() {

		// arrange

		var webPubSubClient = mock(WebPubSubServiceClient.class);
		var destination = new AzureWebPubSubDestination();
		destination.setWebPubSubClient(webPubSubClient);

		// act

		var healthy = destination.isHealthy();

		// assert

		assertThat(healthy).isTrue();
		verifyNoInteractions(webPubSubClient);
	}
}
