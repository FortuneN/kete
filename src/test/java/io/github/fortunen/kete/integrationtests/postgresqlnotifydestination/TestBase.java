package io.github.fortunen.kete.integrationtests.postgresqlnotifydestination;

import java.util.HashMap;
import java.util.Map;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.destinations.postgresqlnotify.PostgresqlNotifyDestination;
import io.github.fortunen.kete.destinations.postgresqlnotify.PostgresqlNotifyDestinationConfig;
import io.github.fortunen.kete.testutils.PostgresqlTestContainer;

public class TestBase {

	protected static final String CHANNEL = "test-channel";

	protected PostgresqlTestContainer container;
	protected PostgresqlNotifyDestination destination;

	@BeforeEach
	void setUp() {
		destination = new PostgresqlNotifyDestination();
	}

	protected void start(PostgresqlTestContainer newContainer) {
		container = newContainer;
		container.start();
		container.awaitReady();
	}

	protected PostgresqlTestContainer createContainer() {
		return new PostgresqlTestContainer(PostgresqlTestContainer.IMAGE, "");
	}

	protected void initializeDestination(Map<String, Object> settings) {

		var map = new HashMap<String, Object>();
		map.put("kind", "postgresql-notify");
		map.put("host", "127.0.0.1");
		map.put("port", container.getMappedPort(PostgresqlTestContainer.PORT));
		map.put("database", PostgresqlTestContainer.DATABASE);
		map.put("username", PostgresqlTestContainer.USERNAME);
		map.put("password", PostgresqlTestContainer.PASSWORD);
		map.put("channel", CHANNEL);
		map.putAll(settings);

		var config = new PostgresqlNotifyDestinationConfig();
		config.setConfiguration(new MapConfiguration(map));
		config.initialize();
		destination.setConfig(config);
		destination.initialize();
	}

	protected static EventMessage createMessage(byte[] eventBody) {
		return new EventMessage("test-realm", "test-event-id", eventBody, "LOGIN", "application/json", "", Constants.EVENT, "", Constants.SUCCESS);
	}

	@AfterEach
	void cleanUp() {

		destination.close();

		if (container != null) {
			container.stop();
			container = null;
		}
	}
}
