package io.github.fortunen.kete.integrationtests.sqlserverservicebrokerdestination;

import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.destinations.sqlserverservicebroker.SqlserverServiceBrokerDestination;
import io.github.fortunen.kete.destinations.sqlserverservicebroker.SqlserverServiceBrokerDestinationConfig;
import io.github.fortunen.kete.testutils.SqlserverTestContainer;

public class TestBase {

	protected static final String SERVICE = "test-service";

	protected SqlserverTestContainer container;
	protected SqlserverServiceBrokerDestination destination;

	@BeforeEach
	void setUp() {
		destination = new SqlserverServiceBrokerDestination();
	}

	protected void start(SqlserverTestContainer newContainer) throws SQLException {
		container = newContainer;
		container.start();
		container.awaitReady();
		container.createServices(SERVICE);
	}

	protected void initializeDestination(Map<String, Object> settings) {

		var map = new HashMap<String, Object>();
		map.put("kind", "sqlserver-service-broker");
		map.put("host", "127.0.0.1");
		map.put("port", container.getMappedPort(SqlserverTestContainer.PORT));
		map.put("database", SqlserverTestContainer.DATABASE);
		map.put("username", SqlserverTestContainer.USERNAME);
		map.put("password", SqlserverTestContainer.PASSWORD);
		map.put("from-service", SqlserverTestContainer.FROM_SERVICE);
		map.put("to-service", SERVICE);
		map.putAll(settings);

		var config = new SqlserverServiceBrokerDestinationConfig();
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
