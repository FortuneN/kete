package io.github.fortunen.kete.unittests.destinations.gcppubsubdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import org.junit.jupiter.api.Test;

import com.google.api.services.pubsub.Pubsub;

import io.github.fortunen.kete.destinations.gcppubsub.GcpPubSubDestination;

public class isHealthyTests {

	@Test
	public void shouldBeHealthyWithoutAskingTheClient() {

		// arrange

		var pubsub = mock(Pubsub.class);
		var destination = new GcpPubSubDestination();
		destination.setPubsub(pubsub);

		// act

		var healthy = destination.isHealthy();

		// assert

		assertThat(healthy).isTrue();
		verifyNoInteractions(pubsub);
	}
}
