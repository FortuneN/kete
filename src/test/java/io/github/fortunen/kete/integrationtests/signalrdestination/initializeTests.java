package io.github.fortunen.kete.integrationtests.signalrdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.HashMap;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.Timeout.ThreadMode;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.DestinationPooledObjectFactory;
import io.github.fortunen.kete.destinations.signalr.SignalRDestinationConfig;
import io.github.fortunen.kete.testutils.SilentServer;

/**
 * A hub that accepts the connection and never answers must count as unreachable, so the
 * route is logged as failed and retried in the background.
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
	public void shouldFailWhenHubNeverAnswers() {

		// arrange

		var map = new HashMap<String, Object>();
		map.put(Constants.KIND, "signalr");
		map.put("url", "http://" + server.getHost() + ":" + server.getPort() + "/hub");
		map.put("hub-method", "Send");
		map.put("timeout-seconds", 1);

		var config = new SignalRDestinationConfig();
		config.setConfiguration(new MapConfiguration(map));
		config.initialize();

		var factory = new DestinationPooledObjectFactory();
		factory.setDestinationConfig(config);

		// act

		var thrown = catchThrowable(factory::create);

		// assert

		assertThat(thrown).hasMessageContaining("failed to connect to SignalR hub within 1 seconds");
		assertThat(server.getAcceptedConnections()).isPositive();
	}
}
