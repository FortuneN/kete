package io.github.fortunen.kete.unittests.destinations.redisstreamdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.destinations.redisstream.RedisStreamDestination;
import io.github.fortunen.kete.destinations.redisstream.RedisStreamDestinationConfig;
import io.lettuce.core.ClientOptions;
import io.lettuce.core.RedisClient;
import io.lettuce.core.RedisURI;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.api.sync.RedisCommands;
import io.lettuce.core.cluster.ClusterClientOptions;
import io.lettuce.core.cluster.RedisClusterClient;
import io.lettuce.core.cluster.api.StatefulRedisClusterConnection;
import io.lettuce.core.cluster.api.sync.RedisAdvancedClusterCommands;
import io.lettuce.core.codec.StringCodec;

@SuppressWarnings("unchecked")
public class initializeTests {

	private static final RedisURI URI = RedisURI.create("redis://localhost:6379");

	private RedisClient client;
	private RedisClusterClient clusterClient;
	private RedisStreamDestination destination;
	private RedisStreamDestinationConfig config;
	private RedisCommands<String, String> commands;
	private RedisAdvancedClusterCommands<String, String> clusterCommands;

	@BeforeEach
	void setUp() {

		client = mock(RedisClient.class);
		commands = mock(RedisCommands.class);
		clusterClient = mock(RedisClusterClient.class);
		config = mock(RedisStreamDestinationConfig.class);
		clusterCommands = mock(RedisAdvancedClusterCommands.class);

		var connection = mock(StatefulRedisConnection.class);
		var clusterConnection = mock(StatefulRedisClusterConnection.class);

		when(connection.isOpen()).thenReturn(true);
		when(connection.sync()).thenReturn(commands);
		when(config.getRedisUri()).thenReturn(URI);
		when(clusterConnection.isOpen()).thenReturn(true);
		when(clusterConnection.sync()).thenReturn(clusterCommands);
		when(config.getClusterNodeUris()).thenReturn(List.of(URI));
		when(client.connect(StringCodec.UTF8, URI)).thenReturn(connection);
		when(clusterClient.connect(StringCodec.UTF8)).thenReturn(clusterConnection);

		destination = new RedisStreamDestination();
		destination.setConfig(config);
	}

	private Throwable initialize(boolean isClusterMode) {

		when(config.isClusterMode()).thenReturn(isClusterMode);

		try (var redisClient = mockStatic(RedisClient.class); var redisClusterClient = mockStatic(RedisClusterClient.class)) {
			redisClient.when(RedisClient::create).thenReturn(client);
			redisClusterClient.when(() -> RedisClusterClient.create(List.of(URI))).thenReturn(clusterClient);
			return catchThrowable(() -> destination.doInitialize());
		}
	}

	@Test
	public void shouldConnectToAStandaloneServerWithTheConfiguredOptions() {

		// arrange

		var options = ClientOptions.create();
		when(commands.ping()).thenReturn("PONG");
		when(config.getClientOptions()).thenReturn(options);

		// act

		var thrown = initialize(false);

		// assert

		var inOrder = inOrder(client);
		inOrder.verify(client).setOptions(options);
		inOrder.verify(client).connect(StringCodec.UTF8, URI);
		assertThat(thrown).isNull();
		assertThat(destination.isHealthy()).isTrue();
	}

	@Test
	public void shouldConnectToAClusterWithTheConfiguredOptions() {

		// arrange

		var options = ClusterClientOptions.create();
		when(clusterCommands.ping()).thenReturn("PONG");
		when(config.getClusterClientOptions()).thenReturn(options);

		// act

		var thrown = initialize(true);

		// assert

		var inOrder = inOrder(clusterClient);
		inOrder.verify(clusterClient).setOptions(options);
		inOrder.verify(clusterClient).connect(StringCodec.UTF8);
		assertThat(thrown).isNull();
		assertThat(destination.isHealthy()).isTrue();
	}

	@Test
	public void shouldFailWhenTheServerDoesNotAnswerThePing() {

		// arrange

		when(commands.ping()).thenReturn("LOADING");
		when(clusterCommands.ping()).thenReturn("CLUSTERDOWN");

		// act

		var standaloneFailure = initialize(false);
		var clusterFailure = initialize(true);

		// assert

		assertThat(standaloneFailure).isInstanceOf(IllegalStateException.class).hasMessage("Redis connection test failed - expected PONG, got: LOADING");
		assertThat(clusterFailure).isInstanceOf(IllegalStateException.class).hasMessage("Redis cluster connection test failed - expected PONG, got: CLUSTERDOWN");
	}
}
