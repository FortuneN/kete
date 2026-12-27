package io.github.fortunen.kete.unittests.utils.sqlserverutils;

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

import io.github.fortunen.kete.utils.SqlserverUtils;

public class executeTests {

	@Test
	public void shouldRunTheStatementWithItsParametersAndTimeout() throws Exception {

		// arrange

		var body = new byte[] { 1, 2 };
		var connection = mock(Connection.class);
		var statement = mock(PreparedStatement.class);
		when(connection.prepareStatement("SELECT f(?, ?)")).thenReturn(statement);

		// act

		SqlserverUtils.execute(new SqlserverUtils.OpenConnection(connection, null), 7, "SELECT f(?, ?)", "first", body);

		// assert

		var inOrder = inOrder(statement);
		inOrder.verify(statement).setQueryTimeout(7);
		inOrder.verify(statement).setObject(1, "first");
		inOrder.verify(statement).setObject(2, body);
		inOrder.verify(statement).execute();
		inOrder.verify(statement).close();
		verifyNoMoreInteractions(statement);
	}

	@Test
	public void shouldCloseTheStatementWhenItFails() throws Exception {

		// arrange

		var connection = mock(Connection.class);
		var statement = mock(PreparedStatement.class);
		var failure = new SQLException("The target service name could not be found.");
		when(connection.prepareStatement("SELECT 1")).thenReturn(statement);
		when(statement.execute()).thenThrow(failure);

		// act

		var thrown = catchThrowable(() -> SqlserverUtils.execute(new SqlserverUtils.OpenConnection(connection, null), 7, "SELECT 1"));

		// assert

		assertThat(thrown).isSameAs(failure);
		verify(statement).close();
	}

	@Test
	public void shouldThrowWhenConnectionNull() {

		// act

		var thrown = catchThrowable(() -> SqlserverUtils.execute(null, 7, "SELECT 1"));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("connection is required");
	}

	@Test
	public void shouldThrowWhenSqlBlank() {

		// act

		var thrown = catchThrowable(() -> SqlserverUtils.execute(new SqlserverUtils.OpenConnection(mock(Connection.class), null), 7, " "));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("sql is required");
	}
}
