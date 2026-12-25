package io.github.fortunen.kete.unittests.destinations.awseventbridgedestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import org.junit.jupiter.api.Test;

import software.amazon.awssdk.services.eventbridge.EventBridgeClient;

import io.github.fortunen.kete.destinations.awseventbridge.AwsEventBridgeDestination;

public class isHealthyTests {

	@Test
	public void shouldBeHealthyWithoutAskingTheClient() {

		// arrange

		var eventBridgeClient = mock(EventBridgeClient.class);
		var destination = new AwsEventBridgeDestination();
		destination.setEventBridgeClient(eventBridgeClient);

		// act

		var healthy = destination.isHealthy();

		// assert

		assertThat(healthy).isTrue();
		verifyNoInteractions(eventBridgeClient);
	}
}
