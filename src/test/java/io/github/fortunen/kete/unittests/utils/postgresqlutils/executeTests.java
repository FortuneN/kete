package io.github.fortunen.kete.unittests.utils.postgresqlutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.PostgresqlUtils;

public class executeTests {

	@Test
	public void shouldRunTheStatementWithItsParametersAndTimeout() throws Exception {

		// arrange

		var connection = mock(Connection.class);
		var statement = mock(PreparedStatement.class);
		when(connection.prepareStatement("SELECT f(?, ?)")).thenReturn(statement);

		// act

		PostgresqlUtils.execute(connection, 7, "SELECT f(?, ?)", "first", "second");

		// assert

		var inOrder = inOrder(statement);
		inOrder.verify(statement).setQueryTimeout(7);
		inOrder.verify(statement).setString(1, "first");
		inOrder.verify(statement).setString(2, "second");
		inOrder.verify(statement).execute();
		inOrder.verify(statement).close();
		verifyNoMoreInteractions(statement);
	}

	@Test
	public void shouldCloseTheStatementWhenItFails() throws Exception {

		// arrange

		var connection = mock(Connection.class);
		var statement = mock(PreparedStatement.class);
		var failure = new SQLException("ERROR: payload string too long");
		when(connection.prepareStatement("SELECT 1")).thenReturn(statement);
		when(statement.execute()).thenThrow(failure);

		// act

		var thrown = catchThrowable(() -> PostgresqlUtils.execute(connection, 7, "SELECT 1"));

		// assert

		assertThat(thrown).isSameAs(failure);
		verify(statement).close();
	}

	@Test
	public void shouldThrowWhenConnectionNull() {

		// act

		var thrown = catchThrowable(() -> PostgresqlUtils.execute(null, 7, "SELECT 1"));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("connection is required");
	}

	@Test
	public void shouldThrowWhenSqlBlank() {

		// act

		var thrown = catchThrowable(() -> PostgresqlUtils.execute(mock(Connection.class), 7, " "));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("sql is required");
	}
}
