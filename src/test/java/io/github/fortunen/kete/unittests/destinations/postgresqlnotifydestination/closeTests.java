package io.github.fortunen.kete.unittests.destinations.postgresqlnotifydestination;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.sql.Connection;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.destinations.postgresqlnotify.PostgresqlNotifyDestination;

public class closeTests {

	@Test
	public void shouldCloseConnection() throws Exception {

		// arrange

		var connection = mock(Connection.class);
		var destination = new PostgresqlNotifyDestination();
		destination.setConnection(connection);

		// act

		destination.close();

		// assert

		verify(connection).close();
	}

	@Test
	public void shouldHandleNullConnection() {

		// arrange

		var destination = new PostgresqlNotifyDestination();

		// act & assert

		assertThatCode(() -> destination.close()).doesNotThrowAnyException();
	}
}
