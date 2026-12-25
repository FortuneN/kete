package io.github.fortunen.kete.unittests.destinations.soapdestination;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.destinations.soap.SoapDestination;

public class isHealthyTests {

	@Test
	public void shouldAlwaysBeHealthyBecauseNoConnectionIsHeld() {

		// arrange

		var destination = new SoapDestination();

		// act

		var healthy = destination.isHealthy();

		// assert

		assertThat(healthy).isTrue();
	}
}
