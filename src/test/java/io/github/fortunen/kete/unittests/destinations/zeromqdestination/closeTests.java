package io.github.fortunen.kete.unittests.destinations.zeromqdestination;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.zeromq.ZContext;
import org.zeromq.ZMQ;

import io.github.fortunen.kete.destinations.zeromq.ZeroMQDestination;
import io.github.fortunen.kete.utils.ValidationUtils;

public class closeTests {

	private ZeroMQDestination destination;

	@BeforeEach
	void setUp() {
		destination = new ZeroMQDestination();
	}

	@AfterEach
	void tearDown() {
		ValidationUtils.tryClose(destination, "destination");
	}

	@Test
	public void shouldCloseSocketAndContext() {

		// arrange

		var socket = mock(ZMQ.Socket.class);
		var context = mock(ZContext.class);
		destination.setSocket(socket);
		destination.setContext(context);

		// act

		destination.close();

		// assert

		verify(socket).close();
		verify(context).close();
	}

	@Test
	public void shouldHandleNullSocketAndContext() {

		// arrange

		destination.setSocket(null);
		destination.setContext(null);

		// act & assert

		assertThatCode(() -> destination.close()).doesNotThrowAnyException();
	}
}
