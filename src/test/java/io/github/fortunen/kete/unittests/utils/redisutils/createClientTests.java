package io.github.fortunen.kete.unittests.utils.redisutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.testutils.SilentServer;
import io.github.fortunen.kete.utils.RedisUtils;
import io.lettuce.core.ClientOptions;
import io.lettuce.core.RedisConnectionException;

public class createClientTests {

	@Test
	public void shouldUseTheGivenOptions() {

		// arrange

		var clientOptions = ClientOptions.builder().autoReconnect(false).build();

		// act

		var client = RedisUtils.createClient(clientOptions);

		// assert

		assertThat(client.getOptions()).isSameAs(clientOptions);

		// cleanup

		client.shutdown(0, 0, TimeUnit.SECONDS);
	}

	@Test
	public void shouldNotShareAClient() {

		// arrange

		var clientOptions = ClientOptions.create();

		// act

		var first = RedisUtils.createClient(clientOptions);
		var second = RedisUtils.createClient(clientOptions);

		// assert

		assertThat(first).isNotSameAs(second);
		assertThat(first.getResources()).isNotSameAs(second.getResources());

		// cleanup

		first.shutdown(0, 0, TimeUnit.SECONDS);
		second.shutdown(0, 0, TimeUnit.SECONDS);
	}

	@Test
	public void shouldGiveUpOnAServerThatNeverAnswers() throws Exception {

		// arrange

		try (var server = new SilentServer()) {

			var material = RedisUtils.createStandalone(new RedisUtils.Settings(server.getHost(), server.getPort(), 0, false, null, null, "kete", 1, 1), TlsMaterial.builder().build());
			var client = RedisUtils.createClient(material.clientOptions());
			var start = System.nanoTime();

			// act

			var thrown = catchThrowable(() -> client.connect(material.redisUri()));

			// assert

			assertThat(thrown).isInstanceOf(RedisConnectionException.class);
			assertThat(Duration.ofNanos(System.nanoTime() - start)).isBetween(Duration.ofMillis(900), Duration.ofSeconds(8));
			assertThat(server.getAcceptedConnections()).isEqualTo(1);

			// cleanup

			client.shutdown(0, 0, TimeUnit.SECONDS);
		}
	}
}
