package io.github.fortunen.kete.unittests.destinations.azurewebpubsubdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.azure.messaging.webpubsub.WebPubSubServiceClient;

import io.github.fortunen.kete.destinations.azurewebpubsub.AzureWebPubSubDestination;
import io.github.fortunen.kete.utils.ValidationUtils;

public class closeTests {

	private AzureWebPubSubDestination destination;

	@BeforeEach
	void setUp() {
		destination = new AzureWebPubSubDestination();
	}

	@AfterEach
	void tearDown() {
		ValidationUtils.tryClose(destination, "destination");
	}

	@Test
	public void shouldClearHubClientCache() {

		// arrange

		destination.getHubClientCache().put("test-hub", mock(WebPubSubServiceClient.class));

		// act

		destination.close();

		// assert

		assertThat(destination.getHubClientCache()).isEmpty();
	}

	@Test
	public void shouldHandleEmptyCache() {

		// act & assert

		assertThatCode(() -> destination.close()).doesNotThrowAnyException();
	}
}
