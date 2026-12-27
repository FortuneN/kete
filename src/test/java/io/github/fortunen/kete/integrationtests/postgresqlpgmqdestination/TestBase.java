package io.github.fortunen.kete.integrationtests.postgresqlpgmqdestination;

import java.util.HashMap;
import java.util.Map;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.destinations.postgresqlpgmq.PostgresqlPgmqDestination;
import io.github.fortunen.kete.destinations.postgresqlpgmq.PostgresqlPgmqDestinationConfig;
import io.github.fortunen.kete.testutils.PostgresqlTestContainer;

public class TestBase {

	protected static final String QUEUE = "test-queue";

	protected PostgresqlTestContainer container;
	protected PostgresqlPgmqDestination destination;

	@BeforeEach
	void setUp() {
		destination = new PostgresqlPgmqDestination();
	}

	protected void start(PostgresqlTestContainer newContainer) {
		container = newContainer;
		container.start();
		container.awaitReady();
	}

	protected PostgresqlTestContainer createContainer() {
		return new PostgresqlTestContainer(PostgresqlTestContainer.PGMQ_IMAGE, PostgresqlTestContainer.createQueueSql(QUEUE));
	}

	protected void initializeDestination(Map<String, Object> settings) {

		var map = new HashMap<String, Object>();
		map.put("kind", "postgresql-pgmq");
		map.put("host", "127.0.0.1");
		map.put("port", container.getMappedPort(PostgresqlTestContainer.PORT));
		map.put("database", PostgresqlTestContainer.DATABASE);
		map.put("username", PostgresqlTestContainer.USERNAME);
		map.put("password", PostgresqlTestContainer.PASSWORD);
		map.put("queue", QUEUE);
		map.putAll(settings);

		var config = new PostgresqlPgmqDestinationConfig();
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
