package io.github.fortunen.kete.integrationtests.kafkadestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.HashMap;
import java.util.concurrent.TimeoutException;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.DestinationPooledObjectFactory;
import io.github.fortunen.kete.destinations.kafka.KafkaDestination;
import io.github.fortunen.kete.destinations.kafka.KafkaDestinationConfig;
import io.github.fortunen.kete.testutils.SilentServer;

/**
 * Keycloak waits for this connection while it starts, so a broker that accepts the
 * connection and never answers must not hold it for much longer than the check itself.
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
	public void shouldGiveUpAndDropConnectionsWhenBrokerNeverAnswers() {

		// arrange

		var map = new HashMap<String, Object>();
		map.put(Constants.KIND, "kafka");
		map.put("bootstrap.servers", server.getHost() + ":" + server.getPort());
		map.put("topic", "keycloak-events");

		var config = new KafkaDestinationConfig();
		config.setConfiguration(new MapConfiguration(map));
		config.initialize();

		var factory = new DestinationPooledObjectFactory();
		factory.setDestinationConfig(config);

		var started = System.nanoTime();

		// act

		var thrown = catchThrowable(factory::create);

		// assert

		var elapsed = Duration.ofNanos(System.nanoTime() - started);

		assertThat(thrown).isInstanceOf(TimeoutException.class);
		assertThat(elapsed).isLessThan(Duration.ofSeconds(KafkaDestination.CLUSTER_DESCRIBE_TIMEOUT_SECONDS + 15L));
		await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(server.getOpenConnections()).isZero());
	}
}
