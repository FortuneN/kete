package io.github.fortunen.kete.unittests.destinations.natsjetstreamdestination;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.destinations.natsjetstream.NatsJetStreamDestination;
import io.github.fortunen.kete.utils.ValidationUtils;
import io.nats.client.Connection;

public class closeTests {

	private NatsJetStreamDestination destination;

	@BeforeEach
	void setUp() {
		destination = new NatsJetStreamDestination();
	}

	@AfterEach
	void tearDown() {
		ValidationUtils.tryClose(destination, "destination");
	}

	@Test
	public void shouldCloseConnection() throws Exception {

		// arrange

		var connection = mock(Connection.class);
		destination.setConnection(connection);

		// act

		destination.close();

		// assert

		verify(connection).close();
	}

	@Test
	public void shouldHandleNullConnection() {

		// arrange

		destination.setConnection(null);

		// act & assert

		assertThatCode(() -> destination.close()).doesNotThrowAnyException();
	}
}
