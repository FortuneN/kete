package io.github.fortunen.kete.unittests.destinations.sqlserverservicebrokerdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.io.InputStream;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.sql.Connection;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.destinations.sqlserverservicebroker.SqlserverServiceBrokerDestination;
import io.github.fortunen.kete.utils.SqlserverUtils;

public class isHealthyTests {

	private final InputStream input = mock(InputStream.class);

	private SqlserverServiceBrokerDestination createDestination() throws IOException {

		var socket = mock(Socket.class);
		when(socket.getInputStream()).thenReturn(input);

		var destination = new SqlserverServiceBrokerDestination();
		destination.setConnection(new SqlserverUtils.OpenConnection(mock(Connection.class), socket));

		return destination;
	}

	@Test
	public void shouldReturnTrueWhenConnectionIsOpen() throws Exception {

		// arrange

		when(input.read()).thenThrow(new SocketTimeoutException("Read timed out"));

		// act & assert

		assertThat(createDestination().isHealthy()).isTrue();
	}

	@Test
	public void shouldReturnFalseWhenTheServerHasEndedTheConnection() throws Exception {

		// arrange

		when(input.read()).thenReturn(-1);

		// act & assert

		assertThat(createDestination().isHealthy()).isFalse();
	}

	@Test
	public void shouldReturnFalseWhenConnectionIsNull() {

		// act & assert

		assertThat(new SqlserverServiceBrokerDestination().isHealthy()).isFalse();
	}
}
