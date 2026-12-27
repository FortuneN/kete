package io.github.fortunen.kete.unittests.destinations.sqlserverservicebrokerdestination;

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
import io.github.fortunen.kete.destinations.sqlserverservicebroker.SqlserverServiceBrokerDestination;
import io.github.fortunen.kete.destinations.sqlserverservicebroker.SqlserverServiceBrokerDestinationConfig;
import io.github.fortunen.kete.utils.SqlserverUtils;
import io.github.fortunen.kete.utils.TemplateUtils;

public class sendTests {

	private PreparedStatement statement;
	private SqlserverServiceBrokerDestination destination;

	@BeforeEach
	void setUp() throws Exception {

		TemplateUtils.clearCache();

		var connection = mock(Connection.class);
		statement = mock(PreparedStatement.class);
		destination = new SqlserverServiceBrokerDestination();
		when(connection.prepareStatement(SqlserverServiceBrokerDestination.SQL)).thenReturn(statement);

		destination.setContract("my-contract");
		destination.setMessageType("my-type");
		destination.setFromService("keycloak");
		destination.setCommandTimeoutSeconds(7);
		destination.setToService("keycloak-events");
		destination.setConfig(createConfig(Map.of()));
		destination.setConnection(new SqlserverUtils.OpenConnection(connection, null));
	}

	private static SqlserverServiceBrokerDestinationConfig createConfig(Map<String, Object> encodings) {

		var settings = new HashMap<String, Object>(Map.of("kind", "sqlserver-service-broker", "host", "localhost", "database", "events", "username", "kete", "from-service", "keycloak", "to-service", "keycloak-events"));
		settings.putAll(encodings);

		var config = new SqlserverServiceBrokerDestinationConfig();
		config.setConfiguration(new MapConfiguration(settings));
		config.initialize();

		return config;
	}

	private static byte[] bytes(String text) {
		return text.getBytes(StandardCharsets.UTF_8);
	}

	private static EventMessage createMessage(byte[] body) {
		return new EventMessage("My-Realm", "evt-001", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);
	}

	@Test
	public void shouldSendTheEventToTheService() throws Exception {

		// act

		destination.send(createMessage(bytes("{\"type\":\"LOGIN\"}")));

		// assert

		var inOrder = inOrder(statement);
		inOrder.verify(statement).setQueryTimeout(7);
		inOrder.verify(statement).setObject(1, "keycloak");
		inOrder.verify(statement).setObject(2, "keycloak-events");
		inOrder.verify(statement).setObject(3, "my-contract");
		inOrder.verify(statement).setObject(4, "my-type");
		inOrder.verify(statement).setObject(5, bytes("{\"type\":\"LOGIN\"}"));
		inOrder.verify(statement).execute();
		inOrder.verify(statement).close();
	}

	@Test
	public void shouldResolveATemplatedServiceAndMessageType() throws Exception {

		// arrange

		destination.setToService("events-${realmLowerCase}");
		destination.setToServiceTemplated(true);
		destination.setMessageType("keycloak-${kindLowerCase}");
		destination.setMessageTypeTemplated(true);

		// act

		destination.send(createMessage(bytes("{}")));

		// assert

		verify(statement).setObject(2, "events-my-realm");
		verify(statement).setObject(4, "keycloak-event");
	}

	@Test
	public void shouldNotResolveNamesThatAreNotTemplated() throws Exception {

		// arrange

		destination.setToService("events-${realmLowerCase}");
		destination.setMessageType("keycloak-${kindLowerCase}");

		// act

		destination.send(createMessage(bytes("{}")));

		// assert

		verify(statement).setObject(2, "events-${realmLowerCase}");
		verify(statement).setObject(4, "keycloak-${kindLowerCase}");
	}

	@Test
	public void shouldSendBytesThatAreNotText() throws Exception {

		// arrange

		var body = new byte[] { 0, (byte) 0xFF, (byte) 0xC3, 0x28 };

		// act

		destination.send(createMessage(body));

		// assert

		verify(statement).setObject(5, body);
	}

	@Test
	public void shouldApplyTheConfiguredEncoding() throws Exception {

		// arrange

		destination.setConfig(createConfig(Map.of("content-transfer-encoding", "base64")));

		// act

		destination.send(createMessage(bytes("{}")));

		// assert

		verify(statement).setObject(5, bytes("e30="));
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

		var failure = new SQLException("The target service name could not be found.");
		when(statement.execute()).thenThrow(failure);

		// act

		var thrown = catchThrowable(() -> destination.send(createMessage(bytes("{}"))));

		// assert

		assertThat(thrown).isSameAs(failure);
	}
}
