package io.github.fortunen.kete.unittests.destinationconfigs.redisstreamdestinationconfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.Assertions.tuple;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.destinations.redisstream.RedisStreamDestinationConfig;
import io.lettuce.core.ClientOptions;
import io.lettuce.core.RedisURI;
import io.lettuce.core.codec.StringCodec;
import io.lettuce.core.protocol.CommandArgs;

public class initializeTests {

	private Map<String, Object> createFullConfig() {
		var map = new HashMap<String, Object>();
		map.put("kind", "redis-stream");
		map.put("host", "redis.example.com");
		map.put("stream", "events");
		map.put("port", "16379");
		map.put("database", "3");
		map.put("username", "user");
		map.put("password", "pass");
		map.put("client-name", "my-client");
		map.put("connection-timeout-seconds", "15");
		map.put("command-timeout-seconds", "90");
		map.put("max-len", "5000");
		map.put("approximate-trimming", "false");
		return map;
	}

	// =========================================================================
	// Required Fields - Host
	// =========================================================================

	@Test
	public void shouldThrowWhenHostIsMissing() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"stream", "test-stream"
		)));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("host is required for standalone mode");
	}

	@Test
	public void shouldThrowWhenHostIsEmpty() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"host", "",
			"stream", "test-stream"
		)));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("host is required for standalone mode");
	}

	@Test
	public void shouldThrowWhenHostIsBlank() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"host", "   ",
			"stream", "test-stream"
		)));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("host is required for standalone mode");
	}

	// =========================================================================
	// Required Fields - Stream
	// =========================================================================

	@Test
	public void shouldThrowWhenStreamIsMissing() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"host", "localhost"
		)));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("stream is required");
	}

	@Test
	public void shouldThrowWhenStreamIsEmpty() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"host", "localhost",
			"stream", ""
		)));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("stream is required");
	}

	@Test
	public void shouldThrowWhenStreamIsBlank() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"host", "localhost",
			"stream", "   "
		)));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("stream is required");
	}

	// =========================================================================
	// Port
	// =========================================================================

	@Test
	public void shouldDefaultToPort6379WhenTlsDisabled() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"host", "localhost",
			"stream", "test-stream"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getPort()).isEqualTo(6379);
	}

	@Test
	public void shouldDefaultToPort6380WhenTlsEnabled() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"host", "localhost",
			"stream", "test-stream",
			"tls.enabled", "true"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getPort()).isEqualTo(6380);
	}

	@Test
	public void shouldUseCustomPort() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"host", "localhost",
			"stream", "test-stream",
			"port", "16379"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getPort()).isEqualTo(16379);
	}

	@Test
	public void shouldThrowWhenPortIsNegative() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"host", "localhost",
			"stream", "test-stream",
			"port", "-1"
		)));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("port must be between 1 and 65535");
	}

	@Test
	public void shouldThrowWhenPortExceedsMax() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"host", "localhost",
			"stream", "test-stream",
			"port", "65536"
		)));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("port must be between 1 and 65535");
	}

	// =========================================================================
	// Database
	// =========================================================================

	@Test
	public void shouldDefaultToDatabase0() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"host", "localhost",
			"stream", "test-stream"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getDatabase()).isEqualTo(0);
	}

	@Test
	public void shouldUseCustomDatabase() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"host", "localhost",
			"stream", "test-stream",
			"database", "5"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getDatabase()).isEqualTo(5);
	}

	@Test
	public void shouldThrowWhenDatabaseIsNegative() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"host", "localhost",
			"stream", "test-stream",
			"database", "-1"
		)));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("database must be non-negative");
	}

	// =========================================================================
	// Username
	// =========================================================================

	@Test
	public void shouldDefaultToEmptyUsername() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"host", "localhost",
			"stream", "test-stream"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getUsername()).isEmpty();
	}

	@Test
	public void shouldUseCustomUsername() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"host", "localhost",
			"stream", "test-stream",
			"username", "redis-user"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getUsername()).isEqualTo("redis-user");
	}

	// =========================================================================
	// Password
	// =========================================================================

	@Test
	public void shouldDefaultToEmptyPassword() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"host", "localhost",
			"stream", "test-stream"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getPassword()).isEmpty();
	}

	@Test
	public void shouldUseCustomPassword() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"host", "localhost",
			"stream", "test-stream",
			"password", "secret123"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getPassword()).isEqualTo("secret123");
	}

	// =========================================================================
	// Client Name
	// =========================================================================

	@Test
	public void shouldDefaultToKeteClientName() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"host", "localhost",
			"stream", "test-stream"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getClientName()).isEqualTo("kete");
	}

	@Test
	public void shouldUseCustomClientName() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"host", "localhost",
			"stream", "test-stream",
			"client-name", "my-app"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getClientName()).isEqualTo("my-app");
	}

	// =========================================================================
	// Connection Timeout
	// =========================================================================

	@Test
	public void shouldDefaultToConnectionTimeout10() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"host", "localhost",
			"stream", "test-stream"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getConnectionTimeoutSeconds()).isEqualTo(RedisStreamDestinationConfig.DEFAULT_CONNECTION_TIMEOUT_SECONDS);
	}

	@Test
	public void shouldUseCustomConnectionTimeout() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"host", "localhost",
			"stream", "test-stream",
			"connection-timeout-seconds", "30"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getConnectionTimeoutSeconds()).isEqualTo(30);
	}

	@Test
	public void shouldApplyConnectionTimeoutAsSocketConnectTimeout() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"host", "localhost",
			"stream", "test-stream",
			"connection-timeout-seconds", "30"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getClientOptions().getSocketOptions().getConnectTimeout()).isEqualTo(Duration.ofSeconds(30));
	}

	@Test
	public void shouldKeepDefaultSocketConnectTimeoutWhenConnectionTimeoutIsZero() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"host", "localhost",
			"stream", "test-stream",
			"connection-timeout-seconds", "0"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getClientOptions().getSocketOptions().getConnectTimeout()).isEqualTo(Duration.ofSeconds(10));
	}

	@Test
	public void shouldThrowWhenConnectionTimeoutIsNegative() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"host", "localhost",
			"stream", "test-stream",
			"connection-timeout-seconds", "-1"
		)));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("connection-timeout-seconds must be non-negative");
	}

	// =========================================================================
	// Command Timeout
	// =========================================================================

	@Test
	public void shouldDefaultToCommandTimeout60() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"host", "localhost",
			"stream", "test-stream"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getCommandTimeoutSeconds()).isEqualTo(RedisStreamDestinationConfig.DEFAULT_COMMAND_TIMEOUT_SECONDS);
	}

	@Test
	public void shouldUseCustomCommandTimeout() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"host", "localhost",
			"stream", "test-stream",
			"command-timeout-seconds", "120"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getCommandTimeoutSeconds()).isEqualTo(120);
	}

	@Test
	public void shouldThrowWhenCommandTimeoutIsNegative() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"host", "localhost",
			"stream", "test-stream",
			"command-timeout-seconds", "-1"
		)));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("command-timeout-seconds must be non-negative");
	}

	// =========================================================================
	// Max Len
	// =========================================================================

	@Test
	public void shouldDefaultToMaxLen0() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"host", "localhost",
			"stream", "test-stream"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getMaxLen()).isEqualTo(0);
	}

	@Test
	public void shouldUseCustomMaxLen() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"host", "localhost",
			"stream", "test-stream",
			"max-len", "1000"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getMaxLen()).isEqualTo(1000);
	}

	@Test
	public void shouldThrowWhenMaxLenIsNegative() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"host", "localhost",
			"stream", "test-stream",
			"max-len", "-1"
		)));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("max-len must be non-negative");
	}

	// =========================================================================
	// Approximate Trimming
	// =========================================================================

	@Test
	public void shouldDefaultToApproximateTrimmingTrue() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"host", "localhost",
			"stream", "test-stream"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.isApproximateTrimming()).isTrue();
	}

	@Test
	public void shouldUseCustomApproximateTrimming() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"host", "localhost",
			"stream", "test-stream",
			"approximate-trimming", "false"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.isApproximateTrimming()).isFalse();
	}

	// =========================================================================
	// Redis URI
	// =========================================================================

	@Test
	public void shouldBuildRedisUri() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"host", "localhost",
			"stream", "test-stream"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getRedisUri()).isNotNull();
		assertThat(config.getRedisUri().getHost()).isEqualTo("localhost");
		assertThat(config.getRedisUri().getPort()).isEqualTo(6379);
		assertThat(config.getRedisUri().getDatabase()).isEqualTo(0);
		assertThat(config.getRedisUri().getTimeout()).isEqualTo(java.time.Duration.ofSeconds(10));
	}

	@Test
	public void shouldBuildRedisUriWithAuthentication() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"host", "localhost",
			"stream", "test-stream",
			"username", "redis-user",
			"password", "secret123"
		)));

		// act

		config.initialize();

		// assert

		var credentials = config.getRedisUri().getCredentialsProvider().resolveCredentials().block();

		assertThat(config.getRedisUri()).isNotNull();
		assertThat(credentials.getUsername()).isEqualTo("redis-user");
		assertThat(credentials.getPassword()).isEqualTo("secret123".toCharArray());
	}

	@Test
	public void shouldBuildRedisUriWithPasswordOnly() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"host", "localhost",
			"stream", "test-stream",
			"password", "secret123"
		)));

		// act

		config.initialize();

		// assert

		var credentials = config.getRedisUri().getCredentialsProvider().resolveCredentials().block();

		assertThat(config.getRedisUri()).isNotNull();
		assertThat(credentials.getPassword()).isEqualTo("secret123".toCharArray());
	}

	@Test
	public void shouldBuildRedisUriWithSslEnabled() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"host", "localhost",
			"stream", "test-stream",
			"tls.enabled", "true"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getRedisUri()).isNotNull();
		assertThat(config.getRedisUri().isSsl()).isTrue();
	}

	// =========================================================================
	// Client Options
	// =========================================================================

	@Test
	public void shouldBuildClientOptions() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"host", "localhost",
			"stream", "test-stream"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getClientOptions()).isNotNull();
		assertThat(config.getClientOptions().isAutoReconnect()).isTrue();
		assertThat(config.getClientOptions().getDisconnectedBehavior()).isEqualTo(ClientOptions.DisconnectedBehavior.REJECT_COMMANDS);
	}

	// =========================================================================
	// Full Configuration
	// =========================================================================

	@Test
	public void shouldInitializeWithAllOptions() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(createFullConfig()));

		// act

		config.initialize();

		// assert

		assertThat(config.getHost()).isEqualTo("redis.example.com");
		assertThat(config.getStream()).isEqualTo("events");
		assertThat(config.getPort()).isEqualTo(16379);
		assertThat(config.getDatabase()).isEqualTo(3);
		assertThat(config.getUsername()).isEqualTo("user");
		assertThat(config.getPassword()).isEqualTo("pass");
		assertThat(config.getClientName()).isEqualTo("my-client");
		assertThat(config.getConnectionTimeoutSeconds()).isEqualTo(15);
		assertThat(config.getCommandTimeoutSeconds()).isEqualTo(90);
		assertThat(config.getMaxLen()).isEqualTo(5000);
		assertThat(config.isApproximateTrimming()).isFalse();
	}

	@Test
	public void shouldTrimApproximatelyOnlyWhenAsked() {

		for (var approximate : new boolean[] { true, false }) {

			// arrange

			var config = new RedisStreamDestinationConfig();
			config.setConfiguration(new MapConfiguration(Map.of(
				"kind", "redis-stream",
				"host", "localhost",
				"stream", "events",
				"max-len", "1000",
				"approximate-trimming", String.valueOf(approximate)
			)));

			// act

			config.initialize();

			// assert

			var arguments = new CommandArgs<>(StringCodec.UTF8);
			config.getStaticXAddArgs().build(arguments);
			assertThat(arguments.toCommandString()).startsWith(approximate ? "MAXLEN ~ 1000" : "MAXLEN 1000");
		}
	}

	@Test
	public void shouldConnectThroughSentinels() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"stream", "events",
			"mode", "sentinel",
			"sentinel-master-id", "main",
			"sentinel-nodes", "sentinel-1:26379,sentinel-2:26380"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getRedisUri().getSentinelMasterId()).isEqualTo("main");
		assertThat(config.getRedisUri().getSentinels()).extracting(RedisURI::getHost, RedisURI::getPort).containsExactly(tuple("sentinel-1", 26379), tuple("sentinel-2", 26380));
	}

	@Test
	public void shouldConnectToClusterNodes() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"stream", "events",
			"mode", "cluster",
			"cluster-nodes", "node-1:7000,node-2:7001"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getClusterNodeUris()).extracting(RedisURI::getHost, RedisURI::getPort).containsExactly(tuple("node-1", 7000), tuple("node-2", 7001));
		assertThat(config.getClusterClientOptions()).isNotNull();
	}

	@Test
	public void shouldThrowWhenSentinelMasterIdIsMissing() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"stream", "events",
			"mode", "sentinel",
			"sentinel-nodes", "sentinel-1:26379"
		)));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("sentinel-master-id is required for sentinel mode");
	}

	@Test
	public void shouldThrowWhenSentinelNodesAreMissing() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"stream", "events",
			"mode", "sentinel",
			"sentinel-master-id", "main"
		)));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("sentinel-nodes is required for sentinel mode");
	}

	@Test
	public void shouldThrowWhenClusterNodesAreMissing() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"stream", "events",
			"mode", "cluster"
		)));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("cluster-nodes is required for cluster mode");
	}

	@Test
	public void shouldIgnoreTheCaseOfTheMode() {

		// arrange

		var config = new RedisStreamDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "redis-stream",
			"stream", "events",
			"mode", "SENTINEL",
			"sentinel-master-id", "main",
			"sentinel-nodes", "sentinel-1:26379"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getRedisUri().getSentinelMasterId()).isEqualTo("main");
	}
}
