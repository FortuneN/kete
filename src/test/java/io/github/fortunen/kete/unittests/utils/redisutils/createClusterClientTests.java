package io.github.fortunen.kete.unittests.utils.redisutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.RedisUtils;
import io.lettuce.core.RedisException;
import io.lettuce.core.RedisURI;
import io.lettuce.core.cluster.ClusterClientOptions;

public class createClusterClientTests {

	private static ServerSocket createServerThatHangsUp() throws IOException {

		var serverSocket = new ServerSocket(0, 0, InetAddress.getLoopbackAddress());

		Thread.ofPlatform().daemon().start(() -> {
			while (!serverSocket.isClosed()) {
				try {
					serverSocket.accept().close();
				} catch (IOException exception) {
					return;
				}
			}
		});

		return serverSocket;
	}

	@Test
	public void shouldUseTheGivenOptions() {

		// arrange

		var clusterClientOptions = ClusterClientOptions.builder().maxRedirects(2).build();

		// act

		var clusterClient = RedisUtils.createClusterClient(List.of(RedisURI.create("redis://n1.example:7001")), clusterClientOptions);

		// assert

		assertThat(clusterClient.getOptions()).isSameAs(clusterClientOptions);

		// cleanup

		clusterClient.shutdown(0, 0, TimeUnit.SECONDS);
	}

	@Test
	public void shouldAskEveryNodeForTheClusterAndNameThemAllWhenNoneAnswers() throws Exception {

		// arrange

		try (var first = createServerThatHangsUp(); var second = createServerThatHangsUp()) {

			var firstUri = RedisURI.create("127.0.0.1", first.getLocalPort());
			var secondUri = RedisURI.create("127.0.0.1", second.getLocalPort());
			var clusterClient = RedisUtils.createClusterClient(List.of(firstUri, secondUri), ClusterClientOptions.create());

			// act

			var thrown = catchThrowable(() -> clusterClient.connect());

			// assert

			assertThat(thrown).isInstanceOf(RedisException.class);
			assertThat(thrown).cause().hasMessageContaining(firstUri.toString()).hasMessageContaining(secondUri.toString());

			// cleanup

			clusterClient.shutdown(0, 0, TimeUnit.SECONDS);
		}
	}

	@Test
	public void shouldThrowWithoutNodes() {

		for (var clusterNodeUris : new List<?>[] { null, List.of() }) {

			// act

			@SuppressWarnings("unchecked")
			var thrown = catchThrowable(() -> RedisUtils.createClusterClient((List<RedisURI>) clusterNodeUris, ClusterClientOptions.create()));

			// assert

			assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("RedisURIs");
		}
	}
}
