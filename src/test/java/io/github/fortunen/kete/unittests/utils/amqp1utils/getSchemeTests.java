package io.github.fortunen.kete.unittests.utils.amqp1utils;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.Amqp1Utils;

public class getSchemeTests {

	@Test
	public void shouldFollowTlsForTheStandardTransport() {

		// act & assert

		assertThat(Amqp1Utils.getScheme("amqp", false)).isEqualTo("amqp");
		assertThat(Amqp1Utils.getScheme("amqp", true)).isEqualTo("amqps");
	}

	@Test
	public void shouldFollowTlsForWebSockets() {

		// act & assert

		assertThat(Amqp1Utils.getScheme("amqp-web-sockets", false)).isEqualTo("amqpws");
		assertThat(Amqp1Utils.getScheme("amqp-web-sockets", true)).isEqualTo("amqpwss");
	}
}
