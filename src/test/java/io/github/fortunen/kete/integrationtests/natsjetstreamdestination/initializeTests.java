package io.github.fortunen.kete.integrationtests.natsjetstreamdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.HashMap;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.Test;

public class initializeTests extends TestBase {

	@Test
	public void shouldNameTheStreamThatDoesNotExist() throws Exception {

		// arrange

		startNatsJetStream();
		var map = new HashMap<String, Object>();
		map.put("servers", getNatsUrl());
		map.put("subject", "test.subject");
		map.put("stream", "ANOTHER_STREAM");
		map.put("authentication-method", "none");
		configureDestination(new MapConfiguration(map));

		// act

		var thrown = catchThrowable(() -> destination.initialize());

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("stream 'ANOTHER_STREAM' does not exist on the NATS server");
	}
}
