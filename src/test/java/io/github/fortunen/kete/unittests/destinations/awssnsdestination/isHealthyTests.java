package io.github.fortunen.kete.unittests.destinations.awssnsdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import org.junit.jupiter.api.Test;

import software.amazon.awssdk.services.sns.SnsClient;

import io.github.fortunen.kete.destinations.awssns.AwsSnsDestination;

public class isHealthyTests {

	@Test
	public void shouldBeHealthyWithoutAskingTheClient() {

		// arrange

		var snsClient = mock(SnsClient.class);
		var destination = new AwsSnsDestination();
		destination.setSnsClient(snsClient);

		// act

		var healthy = destination.isHealthy();

		// assert

		assertThat(healthy).isTrue();
		verifyNoInteractions(snsClient);
	}
}
