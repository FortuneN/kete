package io.github.fortunen.kete.unittests.destinations.gcppubsubdestination;

import static org.assertj.core.api.Assertions.assertThatCode;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.destinations.gcppubsub.GcpPubSubDestination;
import io.github.fortunen.kete.utils.ValidationUtils;

public class closeTests {

	private GcpPubSubDestination destination;

	@BeforeEach
	void setUp() {
		destination = new GcpPubSubDestination();
	}

	@AfterEach
	void tearDown() {
		ValidationUtils.tryClose(destination, "destination");
	}

	@Test
	public void shouldHandleCloseGracefully() {

		// act & assert

		assertThatCode(() -> destination.close()).doesNotThrowAnyException();
	}
}
