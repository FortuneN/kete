package io.github.fortunen.kete.unittests.destinations.awssqsdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import org.junit.jupiter.api.Test;

import software.amazon.awssdk.services.sqs.SqsClient;

import io.github.fortunen.kete.destinations.awssqs.AwsSqsDestination;

public class isHealthyTests {

	@Test
	public void shouldBeHealthyWithoutAskingTheClient() {

		// arrange

		var sqsClient = mock(SqsClient.class);
		var destination = new AwsSqsDestination();
		destination.setSqsClient(sqsClient);

		// act

		var healthy = destination.isHealthy();

		// assert

		assertThat(healthy).isTrue();
		verifyNoInteractions(sqsClient);
	}
}
