package io.github.fortunen.kete.unittests.destinations.postgresqlnotifydestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.destinations.postgresqlnotify.PostgresqlNotifyDestination;
import io.github.fortunen.kete.destinations.postgresqlnotify.PostgresqlNotifyDestinationConfig;
import io.github.fortunen.kete.utils.TemplateUtils;

public class sendTests {

	private Connection connection;
	private PreparedStatement statement;
	private PostgresqlNotifyDestination destination;

	@BeforeEach
	void setUp() throws Exception {

		TemplateUtils.clearCache();

		connection = mock(Connection.class);
		statement = mock(PreparedStatement.class);
		destination = new PostgresqlNotifyDestination();
		when(connection.prepareStatement("SELECT pg_notify(?, ?)")).thenReturn(statement);

		destination.setConnection(connection);
		destination.setCommandTimeoutSeconds(7);
		destination.setChannel("keycloak-events");
		destination.setConfig(createConfig(Map.of()));
	}

	private static PostgresqlNotifyDestinationConfig createConfig(Map<String, Object> encodings) {

		var settings = new HashMap<String, Object>(Map.of("kind", "postgresql-notify", "host", "localhost", "database", "events", "username", "kete", "channel", "keycloak-events"));
		settings.putAll(encodings);

		var config = new PostgresqlNotifyDestinationConfig();
		config.setConfiguration(new MapConfiguration(settings));
		config.initialize();

		return config;
	}

	private static EventMessage createMessage(String body) {
		return new EventMessage("My-Realm", "evt-001", body.getBytes(StandardCharsets.UTF_8), "LOGIN", "application/json", null, Constants.EVENT, null, null);
	}

	@Test
	public void shouldNotifyTheChannel() throws Exception {

		// act

		destination.send(createMessage("{\"type\":\"LOGIN\"}"));

		// assert

		var inOrder = inOrder(statement);
		inOrder.verify(statement).setQueryTimeout(7);
		inOrder.verify(statement).setString(1, "keycloak-events");
		inOrder.verify(statement).setString(2, "{\"type\":\"LOGIN\"}");
		inOrder.verify(statement).execute();
		inOrder.verify(statement).close();
	}

	@Test
	public void shouldResolveATemplatedChannel() throws Exception {

		// arrange

		destination.setChannel("events-${realmLowerCase}");
		destination.setChannelTemplated(true);

		// act

		destination.send(createMessage("{}"));

		// assert

		verify(statement).setString(1, "events-my-realm");
	}

	@Test
	public void shouldNotResolveAChannelThatIsNotTemplated() throws Exception {

		// arrange

		destination.setChannel("events-${realmLowerCase}");

		// act

		destination.send(createMessage("{}"));

		// assert

		verify(statement).setString(1, "events-${realmLowerCase}");
	}

	@Test
	public void shouldReplaceNulBecausePostgresqlRefusesIt() throws Exception {

		// act

		destination.send(createMessage("a\0b"));

		// assert

		verify(statement).setString(2, "a\uFFFDb");
	}

	@Test
	public void shouldApplyTheConfiguredEncoding() throws Exception {

		// arrange

		destination.setConfig(createConfig(Map.of("content-transfer-encoding", "base64")));

		// act

		destination.send(createMessage("{}"));

		// assert

		verify(statement).setString(2, "e30=");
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

		var failure = new SQLException("ERROR: payload string too long");
		when(statement.execute()).thenThrow(failure);

		// act

		var thrown = catchThrowable(() -> destination.send(createMessage("{}")));

		// assert

		assertThat(thrown).isSameAs(failure);
	}
}
