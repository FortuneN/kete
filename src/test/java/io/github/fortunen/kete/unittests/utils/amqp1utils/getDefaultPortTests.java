package io.github.fortunen.kete.unittests.utils.amqp1utils;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.Amqp1Utils;

public class getDefaultPortTests {

	@Test
	public void shouldUseTheRegisteredPortsOfAmqp() {

		// act & assert

		assertThat(Amqp1Utils.getDefaultPort("amqp", false)).isEqualTo(5672);
		assertThat(Amqp1Utils.getDefaultPort("amqp", true)).isEqualTo(5671);
	}

	@Test
	public void shouldUseTheHttpsPortForWebSockets() {

		// act & assert

		assertThat(Amqp1Utils.getDefaultPort("amqp-web-sockets", true)).isEqualTo(443);
		assertThat(Amqp1Utils.getDefaultPort("amqp-web-sockets", false)).isEqualTo(443);
	}
}
