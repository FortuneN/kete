package io.github.fortunen.kete.unittests.utils.redisutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.utils.RedisUtils;

public class createClusterTests {

	@Test
	public void shouldThrowWhenNodesBlank() {

		// arrange

		var settings = new RedisUtils.Settings(null, 6379, 0, false, null, null, "kete", 7, 3);

		for (var blank : new String[] { null, "", " " }) {

			// act

			var thrown = catchThrowable(() -> RedisUtils.createCluster(settings, blank, TlsMaterial.builder().build()));

			// assert

			assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("clusterNodes is required for cluster mode");
		}
	}
}
