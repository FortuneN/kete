package io.github.fortunen.kete.unittests.destinations.awskinesisdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import org.junit.jupiter.api.Test;

import software.amazon.awssdk.services.kinesis.KinesisClient;

import io.github.fortunen.kete.destinations.awskinesis.AwsKinesisDestination;

public class isHealthyTests {

	@Test
	public void shouldBeHealthyWithoutAskingTheClient() {

		// arrange

		var kinesisClient = mock(KinesisClient.class);
		var destination = new AwsKinesisDestination();
		destination.setKinesisClient(kinesisClient);

		// act

		var healthy = destination.isHealthy();

		// assert

		assertThat(healthy).isTrue();
		verifyNoInteractions(kinesisClient);
	}
}
