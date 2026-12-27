package io.github.fortunen.kete.unittests.destinations.postgresqlpgmqdestination;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.sql.Connection;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.destinations.postgresqlpgmq.PostgresqlPgmqDestination;

public class closeTests {

	@Test
	public void shouldCloseConnection() throws Exception {

		// arrange

		var connection = mock(Connection.class);
		var destination = new PostgresqlPgmqDestination();
		destination.setConnection(connection);

		// act

		destination.close();

		// assert

		verify(connection).close();
	}

	@Test
	public void shouldHandleNullConnection() {

		// arrange

		var destination = new PostgresqlPgmqDestination();

		// act & assert

		assertThatCode(() -> destination.close()).doesNotThrowAnyException();
	}
}
