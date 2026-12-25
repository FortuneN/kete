package io.github.fortunen.kete.unittests.destinations.httpdestination;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.destinations.http.HttpDestination;

public class isHealthyTests {

	@Test
	public void shouldAlwaysBeHealthyBecauseNoConnectionIsHeld() {

		// arrange

		var destination = new HttpDestination();

		// act

		var healthy = destination.isHealthy();

		// assert

		assertThat(healthy).isTrue();
	}
}
