package io.github.fortunen.kete.integrationtests.mqtt3destination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.HashMap;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.Timeout.ThreadMode;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.DestinationPooledObjectFactory;
import io.github.fortunen.kete.destinations.mqtt3.Mqtt3DestinationConfig;
import io.github.fortunen.kete.testutils.SilentServer;

/**
 * Keycloak waits for this connection while it starts, so a broker that accepts the
 * connection and never answers must not hold it for longer than the configured time.
 */
public class initializeTests {

	private SilentServer server;

	@BeforeEach
	void setUp() throws Exception {
		server = new SilentServer();
	}

	@AfterEach
	void tearDown() throws Exception {
		server.close();
	}

	@Test
	@Timeout(value = 30, threadMode = ThreadMode.SEPARATE_THREAD)
	public void shouldGiveUpAndDropConnectionWhenBrokerNeverAnswers() {

		// arrange

		var map = new HashMap<String, Object>();
		map.put(Constants.KIND, "mqtt-3");
		map.put("host", server.getHost());
		map.put("port", server.getPort());
		map.put("topic", "keycloak/events");
		map.put("connection-timeout-seconds", 1);

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(map));
		config.initialize();

		var factory = new DestinationPooledObjectFactory();
		factory.setDestinationConfig(config);

		// act

		var thrown = catchThrowable(factory::create);

		// assert

		assertThat(thrown).hasMessageContaining("Timed out");
		assertThat(server.getAcceptedConnections()).isEqualTo(1);
		await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(server.getOpenConnections()).isZero());
	}
}
