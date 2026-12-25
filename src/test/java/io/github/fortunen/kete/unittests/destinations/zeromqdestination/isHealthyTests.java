package io.github.fortunen.kete.unittests.destinations.zeromqdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import org.junit.jupiter.api.Test;
import org.zeromq.ZMQ;

import io.github.fortunen.kete.destinations.zeromq.ZeroMQDestination;

public class isHealthyTests {

	@Test
	public void shouldBeHealthyWithoutAskingTheClient() {

		// arrange

		var socket = mock(ZMQ.Socket.class);
		var destination = new ZeroMQDestination();
		destination.setSocket(socket);

		// act

		var healthy = destination.isHealthy();

		// assert

		assertThat(healthy).isTrue();
		verifyNoInteractions(socket);
	}
}
