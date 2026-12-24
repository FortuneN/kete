package io.github.fortunen.kete.integrationtests.redisstreamdestination;

import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.utility.DockerImageName;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.destinations.redisstream.RedisStreamDestination;
import io.github.fortunen.kete.destinations.redisstream.RedisStreamDestinationConfig;
import io.lettuce.core.ClientOptions;
import io.lettuce.core.Range;
import io.lettuce.core.RedisClient;
import io.lettuce.core.RedisURI;
import io.lettuce.core.SslOptions;
import io.lettuce.core.SslVerifyMode;
import io.lettuce.core.StreamMessage;

public class TestBase {

	protected static final byte[] EMPTY_BYTES = new byte[0];
	protected static final int REDIS_PORT = 6379;
	protected static final int REDIS_TLS_PORT = 6380;
	protected static final Integer[] REDIS_CLUSTER_PORTS = { 7001, 7002, 7003 };

	protected GenericContainer<?> container;
	protected RedisStreamDestination destination;
	protected RedisStreamDestinationConfig config;
	protected TlsMaterial currentTls;

	@BeforeEach
	void setUp() {
		destination = new RedisStreamDestination();
		config = new RedisStreamDestinationConfig();
	}

	protected void configureDestination(MapConfiguration mapConfig) {
		mapConfig.setProperty(Constants.KIND, "redis-stream");
		config.setConfiguration(mapConfig);
		config.initialize();
		destination.setConfig(config);
	}

	@SuppressWarnings("resource")
	protected GenericContainer<?> startRedis() throws Exception {

		cleanUpContainer();

		container = new GenericContainer<>(DockerImageName.parse("redis:7-alpine"))
			.withExposedPorts(REDIS_PORT);
		container.start();

		waitForRedisReady(REDIS_PORT, null);

		return container;
	}

	// three masters in one container, without replicas

	@SuppressWarnings("resource")
	protected GenericContainer<?> startRedisCluster() throws Exception {

		cleanUpContainer();

		var command = new StringBuilder();
		for (var port : REDIS_CLUSTER_PORTS) {
			command.append("redis-server --port ").append(port).append(" --cluster-enabled yes --cluster-config-file nodes-").append(port).append(".conf --save '' --daemonize yes && ");
		}

		container = new GenericContainer<>(DockerImageName.parse("redis:7-alpine"))
			.withExposedPorts(REDIS_CLUSTER_PORTS)
			.withCommand("sh", "-c", command + "sleep infinity");
		container.start();

		var slotsPerNode = 16384 / REDIS_CLUSTER_PORTS.length;

		for (var i = 0; i < REDIS_CLUSTER_PORTS.length; i++) {

			var port = REDIS_CLUSTER_PORTS[i];
			var lastSlot = i == REDIS_CLUSTER_PORTS.length - 1 ? 16383 : (i + 1) * slotsPerNode - 1;

			await().atMost(Duration.ofMinutes(5)).pollInterval(Duration.ofSeconds(1)).until(() -> redisCli(port, "ping").equals("PONG"));

			// clients connect to the addresses the nodes announce, so announce the ports mapped on the host

			redisCli(port, "config", "set", "cluster-announce-ip", "127.0.0.1");
			redisCli(port, "config", "set", "cluster-announce-port", String.valueOf(container.getMappedPort(port)));
			redisCli(port, "config", "set", "cluster-announce-bus-port", String.valueOf(port + 10000));
			redisCli(port, "cluster", "set-config-epoch", String.valueOf(i + 1));
			redisCli(port, "cluster", "addslotsrange", String.valueOf(i * slotsPerNode), String.valueOf(lastSlot));
		}

		for (var i = 1; i < REDIS_CLUSTER_PORTS.length; i++) {
			redisCli(REDIS_CLUSTER_PORTS[0], "cluster", "meet", "127.0.0.1", String.valueOf(REDIS_CLUSTER_PORTS[i]), String.valueOf(REDIS_CLUSTER_PORTS[i] + 10000));
		}

		for (var port : REDIS_CLUSTER_PORTS) {
			await().atMost(Duration.ofMinutes(5)).pollInterval(Duration.ofSeconds(1)).until(() -> {
				var info = redisCli(port, "cluster", "info");
				return info.contains("cluster_state:ok") && info.contains("cluster_known_nodes:" + REDIS_CLUSTER_PORTS.length);
			});
		}

		return container;
	}

	protected String redisCli(int port, String... arguments) throws Exception {

		var command = new ArrayList<>(List.of("redis-cli", "-p", String.valueOf(port)));
		command.addAll(List.of(arguments));

		return container.execInContainer(command.toArray(String[]::new)).getStdout().trim();
	}

	protected GenericContainer<?> startWithServerOnlyTLS(TlsMaterial tls) throws Exception {
		return startRedisWithTls(tls, false);
	}

	protected GenericContainer<?> startWithClientAndServerTLS(TlsMaterial tls) throws Exception {
		return startRedisWithTls(tls, true);
	}

	@SuppressWarnings("resource")
	private GenericContainer<?> startRedisWithTls(TlsMaterial tls, boolean requireClientCert) throws Exception {

		if (tls == null) {
			throw new IllegalArgumentException("TLS material cannot be null");
		}

		if (!tls.isEnabled()) {
			throw new IllegalArgumentException("TLS must be enabled");
		}

		if (tls.getServerCertificatePemFilePath() == null) {
			throw new IllegalStateException("Server certificate PEM file path is null - ensure TLS material is built with withWriteFiles(true)");
		}

		if (tls.getServerPrivateKeyPemFilePath() == null) {
			throw new IllegalStateException("Server private key PEM file path is null - ensure TLS material is built with withWriteFiles(true)");
		}

		if (tls.getCaCertificatePemFilePath() == null) {
			throw new IllegalStateException("CA certificate PEM file path is null - ensure TLS material is built with withWriteFiles(true)");
		}

		cleanUpContainer();
		currentTls = tls;

		var tlsAuthClients = requireClientCert ? "yes" : "no";

		container = new GenericContainer<>(DockerImageName.parse("bitnami/redis@sha256:08863c2c3f4e051fb6139b38fa223e9c13be5033326a59bead182860d899bf98") /* redis 8.8.1; bitnami publishes no versioned tags */)
			.withExposedPorts(REDIS_PORT)
			.withEnv("ALLOW_EMPTY_PASSWORD", "yes")
			.withEnv("REDIS_TLS_ENABLED", "yes")
			.withEnv("REDIS_TLS_CERT_FILE", "/certs/server.crt")
			.withEnv("REDIS_TLS_KEY_FILE", "/certs/server.key")
			.withEnv("REDIS_TLS_CA_FILE", "/certs/ca.crt")
			.withEnv("REDIS_TLS_AUTH_CLIENTS", tlsAuthClients)
			.withCopyToContainer(Transferable.of(tls.getServerCertificatePemBytes(), 0777), "/certs/server.crt")
			.withCopyToContainer(Transferable.of(tls.getServerPrivateKeyPemBytes(), 0777), "/certs/server.key")
			.withCopyToContainer(Transferable.of(tls.getCaCertificatePemBytes(), 0777), "/certs/ca.crt");

		container.start();

		waitForRedisReady(REDIS_PORT, tls);

		return container;
	}

	protected String getHost() {
		return "127.0.0.1";
	}

	protected int getPort() {
		return container.getMappedPort(REDIS_PORT);
	}

	protected int getTlsPort() {
		// In bitnami/redis:latest (Redis 8.x), TLS and non-TLS share the same port
		return container.getMappedPort(REDIS_PORT);
	}

	private void waitForRedisReady(int port, TlsMaterial tls) throws Exception {
		await().atMost(Duration.ofMinutes(5)).pollInterval(Duration.ofSeconds(2)).until(() -> {
			try {
				var uriBuilder = RedisURI.builder()
					.withHost("127.0.0.1")
					.withPort(container.getMappedPort(port));

				if (tls != null && tls.isEnabled()) {
					uriBuilder.withSsl(true).withVerifyPeer(SslVerifyMode.CA);
				}

				var uri = uriBuilder.build();
				var client = RedisClient.create(uri);

				if (tls != null && tls.isEnabled()) {
					var sslOptionsBuilder = SslOptions.builder()
						.jdkSslProvider()
						.trustManager(tls.getTrustManagerFactory());

					// Add key manager for mTLS (client certificate)
					if (tls.getKeyManagerFactory() != null) {
						sslOptionsBuilder.keyManager(tls.getKeyManagerFactory());
					}

					client.setOptions(ClientOptions.builder().sslOptions(sslOptionsBuilder.build()).build());
				}

				var connection = client.connect();
				var pong = connection.sync().ping();
				connection.close();
				client.close();
				return "PONG".equalsIgnoreCase(pong);
			} catch (Exception e) {
				return false;
			}
		});
	}

	protected void cleanUpContainer() {

		if (container != null) {
			try {
				container.stop();
			} catch (Exception exception) {
				// ignore
			}
		}

		container = null;
	}

	@AfterEach
	protected void cleanUp() {

		if (destination != null) {
			try {
				destination.close();
			} catch (Exception exception) {
				// ignore
			}
		}

		destination = null;

		cleanUpContainer();
	}

	protected static EventMessage createMessage(
		String eventId,
		String realm,
		boolean isAdminEvent,
		String eventType,
		String contentType,
		byte[] eventBody,
		String resourceType,
		String operationType
	) {
		return new EventMessage(
			realm != null ? realm : "",
			eventId != null ? eventId : "",
			eventBody != null ? eventBody : EMPTY_BYTES,
			eventType != null ? eventType : "",
			contentType != null ? contentType : "",
			resourceType != null ? resourceType : "",
			isAdminEvent ? Constants.ADMIN_EVENT : Constants.EVENT,
			operationType != null ? operationType : "",
			"SUCCESS"
		);
	}

	protected List<StreamMessage<String, String>> readFromStream(String stream) throws Exception {
		return readFromStream(stream, null);
	}

	protected List<StreamMessage<String, String>> readFromStreamWithTls(String stream, TlsMaterial tls) throws Exception {
		return readFromStream(stream, tls);
	}

	private List<StreamMessage<String, String>> readFromStream(String stream, TlsMaterial tls) throws Exception {

		// In bitnami/redis:latest (Redis 8.x), TLS and non-TLS share the same port
		var port = REDIS_PORT;

		var uriBuilder = RedisURI.builder()
			.withHost("127.0.0.1")
			.withPort(container.getMappedPort(port));

		if (tls != null && tls.isEnabled()) {
			uriBuilder.withSsl(true).withVerifyPeer(SslVerifyMode.CA);
		}

		var uri = uriBuilder.build();
		var client = RedisClient.create(uri);

		if (tls != null && tls.isEnabled()) {
			var sslOptionsBuilder = SslOptions.builder()
				.jdkSslProvider()
				.trustManager(tls.getTrustManagerFactory());

			// Add key manager for mTLS (client certificate)
			if (tls.getKeyManagerFactory() != null) {
				sslOptionsBuilder.keyManager(tls.getKeyManagerFactory());
			}

			client.setOptions(ClientOptions.builder().sslOptions(sslOptionsBuilder.build()).build());
		}

		try (var connection = client.connect()) {
			var messages = connection.sync().xrange(stream, Range.unbounded());
			return messages;
		} finally {
			client.close();
		}
	}
}
