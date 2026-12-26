package io.github.fortunen.kete.unittests.destinations.redisstreamdestination;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.destinations.redisstream.RedisStreamDestination;
import io.github.fortunen.kete.utils.ValidationUtils;
import io.lettuce.core.RedisClient;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.cluster.RedisClusterClient;
import io.lettuce.core.cluster.api.StatefulRedisClusterConnection;

@SuppressWarnings("unchecked")
public class closeTests {

	private RedisStreamDestination destination;

	@BeforeEach
	void setUp() {
		destination = new RedisStreamDestination();
	}

	@AfterEach
	void tearDown() {
		ValidationUtils.tryClose(destination, "destination");
	}

	@Test
	public void shouldCloseStandaloneResources() {

		// arrange

		var connection = mock(StatefulRedisConnection.class);
		var client = mock(RedisClient.class);
		destination.setConnection(connection);
		destination.setClient(client);

		// act

		destination.close();

		// assert

		verify(connection).close();
		verify(client).close();
	}

	@Test
	public void shouldCloseClusterResources() {

		// arrange

		var clusterConnection = mock(StatefulRedisClusterConnection.class);
		var clusterClient = mock(RedisClusterClient.class);
		destination.setClusterConnection(clusterConnection);
		destination.setClusterClient(clusterClient);

		// act

		destination.close();

		// assert

		verify(clusterConnection).close();
		verify(clusterClient).close();
	}

	@Test
	public void shouldHandleNullResources() {

		// arrange

		destination.setConnection(null);
		destination.setClient(null);
		destination.setClusterConnection(null);
		destination.setClusterClient(null);

		// act & assert

		assertThatCode(() -> destination.close()).doesNotThrowAnyException();
	}
}
