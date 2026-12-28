package io.github.fortunen.kete.utils;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.apache.commons.configuration2.MapConfiguration;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.TlsMaterial;
import io.lettuce.core.ClientOptions;
import io.lettuce.core.RedisClient;
import io.lettuce.core.RedisURI;
import io.lettuce.core.SocketOptions;
import io.lettuce.core.SslOptions;
import io.lettuce.core.XAddArgs;
import io.lettuce.core.api.sync.RedisCommands;
import io.lettuce.core.cluster.ClusterClientOptions;
import io.lettuce.core.cluster.RedisClusterClient;
import io.lettuce.core.cluster.api.sync.RedisAdvancedClusterCommands;

public final class RedisUtils {

	private RedisUtils() {}

	public static final String MODE_CLUSTER = "cluster";
	public static final String MODE_SENTINEL = "sentinel";
	public static final String MODE_STANDALONE = "standalone";
	public static final int DEFAULT_SENTINEL_PORT = 26379;
	public static final String STREAM_FIELD_BODY = "body";
	public static final String SENTINEL_NODES = "sentinel-nodes";
	public static final String CLUSTER_NODES = "cluster-nodes";
	public static final String SENTINEL_MASTER_ID = "sentinel-master-id";

	// what every Redis destination needs to build its Lettuce URI and client options

	public record Settings(String host, int port, int database, boolean hasDatabase, String username, String password, String clientName, int commandTimeoutSeconds, int connectionTimeoutSeconds) {

		public Settings {
			ValidationUtils.requireNonNull(clientName, "clientName is required");
			ValidationUtils.requireNonNegative(commandTimeoutSeconds, "commandTimeoutSeconds must be non-negative");
			ValidationUtils.requireNonNegative(connectionTimeoutSeconds, "connectionTimeoutSeconds must be non-negative");
		}
	}

	public record ClientMaterial(RedisURI redisUri, ClientOptions clientOptions, List<RedisURI> clusterNodeUris, ClusterClientOptions clusterClientOptions) {}

	// each mode has settings of its own, which are only read and required in that mode

	public static ClientMaterial createClientMaterial(String mode, Settings settings, MapConfiguration configuration, TlsMaterial tls) {

		ValidationUtils.requireNonNull(mode, "mode is required");
		ValidationUtils.requireNonNull(configuration, "configuration is required");

		return switch (mode) {
			case MODE_STANDALONE -> createStandalone(settings, tls);
			case MODE_SENTINEL -> createSentinel(settings,
				ValidationUtils.requireNonBlank(configuration.getString(SENTINEL_MASTER_ID, "").trim(), SENTINEL_MASTER_ID + " is required for sentinel mode"),
				ValidationUtils.requireNonBlank(configuration.getString(SENTINEL_NODES, "").trim(), SENTINEL_NODES + " is required for sentinel mode"),
				tls);
			case MODE_CLUSTER -> createCluster(settings,
				ValidationUtils.requireNonBlank(configuration.getString(CLUSTER_NODES, "").trim(), CLUSTER_NODES + " is required for cluster mode"),
				tls);
			default -> throw new IllegalStateException("unsupported mode: '" + mode + "' — valid options: standalone, sentinel, cluster");
		};
	}

	public static SslOptions createSslOptions(TlsMaterial tls) {

		ValidationUtils.requireNonNull(tls, "tls is required");

		if (!tls.isEnabled()) {
			return null;
		}

		return SslOptions.builder()
			.jdkSslProvider()
			.keyManager(tls.getKeyManagerFactory())
			.trustManager(tls.getTrustManagerFactory())
			.build();
	}

	public static ClientMaterial createStandalone(Settings settings, TlsMaterial tls) {

		ValidationUtils.requireNonNull(settings, "settings is required");
		ValidationUtils.requireNonNull(tls, "tls is required");
		ValidationUtils.requireNonBlank(settings.host(), "host is required for standalone mode");

		var uriBuilder = RedisURI.builder()
			.withHost(settings.host())
			.withPort(settings.port())
			.withClientName(settings.clientName());

		if (settings.hasDatabase()) {
			uriBuilder.withDatabase(settings.database());
		}

		applyCommonUriSettings(uriBuilder, settings, tls);

		return new ClientMaterial(uriBuilder.build(), createClientOptions(settings, tls), null, null);
	}

	public static ClientMaterial createSentinel(Settings settings, String sentinelMasterId, String sentinelNodes, TlsMaterial tls) {

		ValidationUtils.requireNonNull(settings, "settings is required");
		ValidationUtils.requireNonBlank(sentinelMasterId, "sentinelMasterId is required for sentinel mode");
		ValidationUtils.requireNonBlank(sentinelNodes, "sentinelNodes is required for sentinel mode");
		ValidationUtils.requireNonNull(tls, "tls is required");

		var nodes = sentinelNodes.split(",");
		var first = parseHostAndPort(nodes[0], DEFAULT_SENTINEL_PORT);
		var uriBuilder = RedisURI.Builder.sentinel(first.host(), first.port(), sentinelMasterId);

		for (var i = 1; i < nodes.length; i++) {
			var node = parseHostAndPort(nodes[i], DEFAULT_SENTINEL_PORT);
			uriBuilder.withSentinel(node.host(), node.port());
		}

		uriBuilder.withClientName(settings.clientName());

		if (settings.hasDatabase()) {
			uriBuilder.withDatabase(settings.database());
		}

		applyCommonUriSettings(uriBuilder, settings, tls);

		return new ClientMaterial(uriBuilder.build(), createClientOptions(settings, tls), null, null);
	}

	public static ClientMaterial createCluster(Settings settings, String clusterNodes, TlsMaterial tls) {

		ValidationUtils.requireNonNull(settings, "settings is required");
		ValidationUtils.requireNonBlank(clusterNodes, "clusterNodes is required for cluster mode");
		ValidationUtils.requireNonNull(tls, "tls is required");

		var nodeUris = new ArrayList<RedisURI>();

		for (var entry : clusterNodes.split(",")) {

			var node = parseHostAndPort(entry, settings.port());

			var nodeUriBuilder = RedisURI.builder()
				.withHost(node.host())
				.withPort(node.port())
				.withClientName(settings.clientName());

			applyCommonUriSettings(nodeUriBuilder, settings, tls);

			nodeUris.add(nodeUriBuilder.build());
		}

		// REJECT_COMMANDS: commands issued while disconnected fail fast instead of buffering until the timeout

		var optionsBuilder = ClusterClientOptions.builder().autoReconnect(true).disconnectedBehavior(ClientOptions.DisconnectedBehavior.REJECT_COMMANDS);

		if (settings.connectionTimeoutSeconds() > 0) {
			optionsBuilder.socketOptions(SocketOptions.builder().connectTimeout(Duration.ofSeconds(settings.connectionTimeoutSeconds())).build());
		}

		var sslOptions = createSslOptions(tls);

		if (ValidationUtils.isNotNull(sslOptions)) {
			optionsBuilder.sslOptions(sslOptions);
		}

		return new ClientMaterial(null, null, nodeUris, optionsBuilder.build());
	}

	public static RedisClient createClient(ClientOptions clientOptions) {

		var client = RedisClient.create();

		client.setOptions(clientOptions);

		return client;
	}

	public static RedisClusterClient createClusterClient(List<RedisURI> clusterNodeUris, ClusterClientOptions clusterClientOptions) {

		var clusterClient = RedisClusterClient.create(clusterNodeUris);

		clusterClient.setOptions(clusterClientOptions);

		return clusterClient;
	}

	public static void verifyConnection(RedisCommands<String, String> commands) {

		ValidationUtils.requireNonNull(commands, "commands is required");

		var pong = commands.ping();

		ValidationUtils.requireTrue("PONG".equalsIgnoreCase(pong), "Redis connection test failed - expected PONG, got: " + pong);
	}

	public static void verifyClusterConnection(RedisAdvancedClusterCommands<String, String> clusterCommands) {

		ValidationUtils.requireNonNull(clusterCommands, "clusterCommands is required");

		var pong = clusterCommands.ping();

		ValidationUtils.requireTrue("PONG".equalsIgnoreCase(pong), "Redis cluster connection test failed - expected PONG, got: " + pong);
	}

	// a stream keeps every entry when maxLen is 0

	public static XAddArgs createXAddArgs(long maxLen, boolean approximateTrimming) {

		var xAddArgs = new XAddArgs();

		if (maxLen > 0) {

			xAddArgs.maxlen(maxLen);

			if (approximateTrimming) {
				xAddArgs.approximateTrimming();
			}
		}

		return xAddArgs;
	}

	public static Map<String, String> createStreamFields(EventMessage message, Set<Map.Entry<String, String>> customHeaders) {

		ValidationUtils.requireNonNull(message, "message is required");
		ValidationUtils.requireNonNull(customHeaders, "customHeaders is required");

		var fields = new LinkedHashMap<String, String>();

		for (var entry : customHeaders) {
			fields.put(entry.getKey(), entry.getValue());
		}

		fields.put(Constants.MESSAGE_HEADER_EVENT_KIND, message.kind());
		fields.put(Constants.MESSAGE_HEADER_EVENT_TYPE, message.eventType());
		fields.put(Constants.MESSAGE_HEADER_CONTENT_TYPE, message.contentType());
		fields.put(STREAM_FIELD_BODY, new String(message.eventBody(), StandardCharsets.UTF_8));

		return fields;
	}

	// command timeout, authentication and TLS are the same for every mode; the Lettuce default
	// command timeout (60 s) would turn a dead connection into a minute-long stall per send

	private static void applyCommonUriSettings(RedisURI.Builder uriBuilder, Settings settings, TlsMaterial tls) {

		uriBuilder.withTimeout(Duration.ofSeconds(settings.commandTimeoutSeconds()));

		if (ValidationUtils.isNotBlank(settings.password())) {
			if (ValidationUtils.isNotBlank(settings.username())) {
				uriBuilder.withAuthentication(settings.username(), settings.password().toCharArray());
			} else {
				uriBuilder.withPassword(settings.password().toCharArray());
			}
		}

		if (tls.isEnabled()) {
			uriBuilder.withSsl(true);
			uriBuilder.withVerifyPeer(tls.isVerifyHostname());
		}
	}

	// REJECT_COMMANDS: commands issued while disconnected fail fast instead of buffering until
	// the timeout (route retry and pool replacement handle the failure)

	private static ClientOptions createClientOptions(Settings settings, TlsMaterial tls) {

		var optionsBuilder = ClientOptions.builder().autoReconnect(true).disconnectedBehavior(ClientOptions.DisconnectedBehavior.REJECT_COMMANDS);

		if (settings.connectionTimeoutSeconds() > 0) {
			optionsBuilder.socketOptions(SocketOptions.builder().connectTimeout(Duration.ofSeconds(settings.connectionTimeoutSeconds())).build());
		}

		var sslOptions = createSslOptions(tls);

		if (ValidationUtils.isNotNull(sslOptions)) {
			optionsBuilder.sslOptions(sslOptions);
		}

		return optionsBuilder.build();
	}

	private record HostAndPort(String host, int port) {}

	private static HostAndPort parseHostAndPort(String entry, int defaultPort) {

		var parts = entry.trim().split(":");

		return new HostAndPort(parts[0], parts.length > 1 ? Integer.parseInt(parts[1]) : defaultPort);
	}
}
