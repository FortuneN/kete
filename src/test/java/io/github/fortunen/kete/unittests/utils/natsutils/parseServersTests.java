package io.github.fortunen.kete.unittests.utils.natsutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.NatsUtils;

public class parseServersTests {

	@Test
	public void shouldReturnASingleServer() {

		// act

		var servers = NatsUtils.parseServers("nats://a.example:4222");

		// assert

		assertThat(servers).containsExactly("nats://a.example:4222");
	}

	@Test
	public void shouldKeepTheOrderAndLeaveOutSpacesAndEmptyEntries() {

		// act

		var servers = NatsUtils.parseServers(",, tls://b.example:4222\t,\r\n nats://a.example ,  ,[::1]:4222,");

		// assert

		assertThat(servers).containsExactly("tls://b.example:4222", "nats://a.example", "[::1]:4222");
	}

	@Test
	public void shouldThrowWhenServersBlank() {

		for (var blank : new String[] { null, "", " \t\n", ",", " , ,\t" }) {

			// act

			var thrown = catchThrowable(() -> NatsUtils.parseServers(blank));

			// assert

			assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("servers is required");
		}
	}
}
