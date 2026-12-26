package io.github.fortunen.kete.unittests.destinations.postgresqlpgmqdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.fasterxml.jackson.databind.JsonNode;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.destinations.postgresqlpgmq.PostgresqlPgmqDestination;
import io.github.fortunen.kete.utils.JsonUtils;
import io.github.fortunen.kete.utils.TemplateUtils;

public class sendTests {

	private Connection connection;
	private PreparedStatement statement;
	private PostgresqlPgmqDestination destination;

	@BeforeEach
	void setUp() throws Exception {

		TemplateUtils.clearCache();

		connection = mock(Connection.class);
		statement = mock(PreparedStatement.class);
		destination = new PostgresqlPgmqDestination();
		when(connection.prepareStatement("SELECT pgmq.send(?, ?::jsonb, ?::jsonb)")).thenReturn(statement);

		destination.setConnection(connection);
		destination.setCommandTimeoutSeconds(7);
		destination.setQueue("keycloak_events");
		destination.setCustomHeaders(Map.of());
	}

	private static EventMessage createMessage(String body) {
		return new EventMessage("My-Realm", "evt-001", body.getBytes(StandardCharsets.UTF_8), "LOGIN", "application/json", null, Constants.EVENT, null, null);
	}

	private JsonNode captureHeaders() throws SQLException {

		var headers = ArgumentCaptor.forClass(String.class);
		verify(statement).setString(eq(3), headers.capture());

		return JsonUtils.parseJson(headers.getValue());
	}

	@Test
	public void shouldSendToTheQueue() throws Exception {

		// act

		destination.send(createMessage("{\"type\":\"LOGIN\"}"));

		// assert

		var inOrder = inOrder(statement);
		inOrder.verify(statement).setQueryTimeout(7);
		inOrder.verify(statement).setString(1, "keycloak_events");
		inOrder.verify(statement).setString(2, "{\"type\":\"LOGIN\"}");
		inOrder.verify(statement).execute();
		inOrder.verify(statement).close();
		assertThat(captureHeaders()).isEqualTo(JsonUtils.parseJson("{\"eventkind\":\"EVENT\",\"eventtype\":\"LOGIN\",\"contenttype\":\"application/json\"}"));
	}

	@Test
	public void shouldSendCustomHeadersButKeepTheBuiltInOnes() throws Exception {

		// arrange

		var customHeaders = Map.of("x-source", "keycloak \"26\"", "eventtype", "SOMETHING_ELSE");
		destination.setCustomHeaders(customHeaders);

		// act

		destination.send(createMessage("{}"));

		// assert

		assertThat(captureHeaders()).isEqualTo(JsonUtils.parseJson("{\"x-source\":\"keycloak \\\"26\\\"\",\"eventkind\":\"EVENT\",\"eventtype\":\"LOGIN\",\"contenttype\":\"application/json\"}"));
		assertThat(destination.getCustomHeaders()).isSameAs(customHeaders).containsEntry("eventtype", "SOMETHING_ELSE");
	}

	@Test
	public void shouldResolveATemplatedQueue() throws Exception {

		// arrange

		destination.setQueue("events-${realmLowerCase}");
		destination.setQueueTemplated(true);

		// act

		destination.send(createMessage("{}"));

		// assert

		verify(statement).setString(1, "events-my-realm");
	}

	@Test
	public void shouldNotResolveAQueueThatIsNotTemplated() throws Exception {

		// arrange

		destination.setQueue("events-${realmLowerCase}");

		// act

		destination.send(createMessage("{}"));

		// assert

		verify(statement).setString(1, "events-${realmLowerCase}");
	}

	@Test
	public void shouldReplaceCharactersThatJsonbRefuses() throws Exception {

		// act

		destination.send(createMessage("{\"username\":\"a\\u0000b\\ud800\"}"));

		// assert

		verify(statement).setString(2, "{\"username\":\"a\\ufffdb\\ufffd\"}");
	}

	@Test
	public void shouldThrowWhenMessageIsNull() {

		// act

		var thrown = catchThrowable(() -> destination.doSend(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("message is required");
	}

	@Test
	public void shouldFailWhenTheServerRefusesTheEvent() throws Exception {

		// arrange

		var failure = new SQLException("ERROR: relation \"pgmq.q_keycloak_events\" does not exist");
		when(statement.execute()).thenThrow(failure);

		// act

		var thrown = catchThrowable(() -> destination.send(createMessage("{}")));

		// assert

		assertThat(thrown).isSameAs(failure);
	}
}
