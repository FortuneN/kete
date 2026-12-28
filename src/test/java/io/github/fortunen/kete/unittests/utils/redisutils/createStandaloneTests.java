package io.github.fortunen.kete.unittests.utils.redisutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.utils.RedisUtils;

public class createStandaloneTests {

	private static RedisUtils.Settings withHost(String host) {
		return new RedisUtils.Settings(host, 6379, 5, false, null, null, "kete", 7, 3);
	}

	@Test
	public void shouldNotChooseADatabaseThatIsNotConfigured() {

		// act

		var material = RedisUtils.createStandalone(withHost("redis.example"), TlsMaterial.builder().build());

		// assert

		assertThat(material.redisUri().getDatabase()).isZero();
	}

	@Test
	public void shouldThrowWhenHostNullOrBlank() {

		for (var blank : new String[] { null, " " }) {

			// act

			var thrown = catchThrowable(() -> RedisUtils.createStandalone(withHost(blank), TlsMaterial.builder().build()));

			// assert

			assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("host is required for standalone mode");
		}
	}
}
