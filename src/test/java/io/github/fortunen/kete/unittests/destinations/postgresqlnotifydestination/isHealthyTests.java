package io.github.fortunen.kete.unittests.destinations.postgresqlnotifydestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.SQLException;

import org.junit.jupiter.api.Test;
import org.postgresql.PGConnection;

import io.github.fortunen.kete.destinations.postgresqlnotify.PostgresqlNotifyDestination;

public class isHealthyTests {

	private final PGConnection driverConnection = mock(PGConnection.class);

	private PostgresqlNotifyDestination createDestination() throws SQLException {

		var connection = mock(Connection.class);
		when(connection.unwrap(PGConnection.class)).thenReturn(driverConnection);

		var destination = new PostgresqlNotifyDestination();
		destination.setConnection(connection);

		return destination;
	}

	@Test
	public void shouldReturnTrueWhenConnectionIsOpen() throws Exception {

		// act & assert

		assertThat(createDestination().isHealthy()).isTrue();
	}

	@Test
	public void shouldReturnFalseWhenTheServerHasEndedTheConnection() throws Exception {

		// arrange

		when(driverConnection.getNotifications(1)).thenThrow(new SQLException("FATAL: terminating connection due to administrator command"));

		// act & assert

		assertThat(createDestination().isHealthy()).isFalse();
	}

	@Test
	public void shouldReturnFalseWhenConnectionIsNull() {

		// act & assert

		assertThat(new PostgresqlNotifyDestination().isHealthy()).isFalse();
	}
}
