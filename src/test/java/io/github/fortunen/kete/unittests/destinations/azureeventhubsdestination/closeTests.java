package io.github.fortunen.kete.unittests.destinations.azureeventhubsdestination;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.azure.messaging.eventhubs.EventHubProducerClient;

import io.github.fortunen.kete.destinations.azureeventhubs.AzureEventHubsDestination;
import io.github.fortunen.kete.utils.ValidationUtils;

public class closeTests {

	private AzureEventHubsDestination destination;

	@BeforeEach
	void setUp() {
		destination = new AzureEventHubsDestination();
	}

	@AfterEach
	void tearDown() {
		ValidationUtils.tryClose(destination, "destination");
	}

	@Test
	public void shouldCloseProducerClient() {

		// arrange

		var producerClient = mock(EventHubProducerClient.class);
		destination.setProducerClient(producerClient);

		// act

		destination.close();

		// assert

		verify(producerClient).close();
	}

	@Test
	public void shouldHandleNullProducerClient() {

		// arrange

		destination.setProducerClient(null);

		// act & assert

		assertThatCode(() -> destination.close()).doesNotThrowAnyException();
	}
}
