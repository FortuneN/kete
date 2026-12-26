package io.github.fortunen.kete.unittests.destinations.socketiodestination;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.destinations.socketio.SocketIODestination;
import io.github.fortunen.kete.utils.ValidationUtils;
import io.socket.client.Socket;

public class closeTests {

	private SocketIODestination destination;

	@BeforeEach
	void setUp() {
		destination = new SocketIODestination();
	}

	@AfterEach
	void tearDown() {
		ValidationUtils.tryClose(destination, "destination");
	}

	@Test
	public void shouldCloseSocket() {

		// arrange

		var socket = mock(Socket.class);
		destination.setSocket(socket);

		// act

		destination.close();

		// assert

		verify(socket).close();
	}

	@Test
	public void shouldHandleNullSocket() {

		// arrange

		destination.setSocket(null);

		// act & assert

		assertThatCode(() -> destination.close()).doesNotThrowAnyException();
	}
}
