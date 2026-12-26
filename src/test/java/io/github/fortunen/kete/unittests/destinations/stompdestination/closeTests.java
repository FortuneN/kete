package io.github.fortunen.kete.unittests.destinations.stompdestination;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.apache.activemq.transport.stomp.StompConnection;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.destinations.stomp.StompDestination;
import io.github.fortunen.kete.utils.ValidationUtils;

public class closeTests {

	private StompDestination destination;

	@BeforeEach
	void setUp() {
		destination = new StompDestination();
	}

	@AfterEach
	void tearDown() {
		ValidationUtils.tryClose(destination, "destination");
	}

	@Test
	public void shouldCloseConnection() throws Exception {

		// arrange

		var connection = mock(StompConnection.class);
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
