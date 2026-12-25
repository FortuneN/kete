package io.github.fortunen.kete.unittests.destinations.gcpcloudtasksdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import org.junit.jupiter.api.Test;

import io.grpc.ManagedChannel;

import io.github.fortunen.kete.destinations.gcpcloudtasks.GcpCloudTasksDestination;

public class isHealthyTests {

	@Test
	public void shouldBeHealthyWithoutAskingTheClient() {

		// arrange

		var channel = mock(ManagedChannel.class);
		var destination = new GcpCloudTasksDestination();
		destination.setChannel(channel);

		// act

		var healthy = destination.isHealthy();

		// assert

		assertThat(healthy).isTrue();
		verifyNoInteractions(channel);
	}
}
