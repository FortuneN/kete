package io.github.fortunen.kete.integrationtests.stompdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.HashMap;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.Test;

public class initializeTests extends TestBase {

	@Test
	public void shouldSayWhyTheBrokerRefusesTheConnection() throws Exception {

		// arrange

		startArtemis();
		var map = new HashMap<String, Object>();
		map.put("host", "127.0.0.1");
		map.put("port", String.valueOf(getStompPort()));
		map.put("username", USERNAME);
		map.put("password", "wrong");
		map.put("destination", "test-events");
		configureDestination(new MapConfiguration(map));

		// act

		var thrown = catchThrowable(() -> destination.initialize());

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessageStartingWith("STOMP connection refused: ERROR : ").hasMessageContaining("User name [admin] or password is invalid");
		assertThat(destination.isHealthy()).isFalse();
	}
}
