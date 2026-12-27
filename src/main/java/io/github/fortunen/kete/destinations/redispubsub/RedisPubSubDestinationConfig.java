package io.github.fortunen.kete.destinations.redispubsub;

import io.github.fortunen.kete.utils.RedisUtils;
import io.github.fortunen.kete.DestinationConfig;
import io.github.fortunen.kete.utils.TemplateUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import io.lettuce.core.ClientOptions;
import io.lettuce.core.RedisURI;
import io.lettuce.core.cluster.ClusterClientOptions;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.SneakyThrows;

import java.util.List;
import java.util.Locale;

@Data
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true, exclude = {"password"})
public class RedisPubSubDestinationConfig extends DestinationConfig {

	public static final String HOST = "host";
	public static final String PORT = "port";
	public static final String MODE = "mode";
	public static final int DEFAULT_PORT = 6379;
	public static final int DEFAULT_DATABASE = 0;
	public static final String CHANNEL = "channel";
	public static final int DEFAULT_TLS_PORT = 6380;
	public static final String USERNAME = "username";
	public static final String PASSWORD = "password";
	public static final String DATABASE = "database";
	public static final String CLIENT_NAME = "client-name";
	public static final String CLUSTER_NODES = RedisUtils.CLUSTER_NODES;
	public static final String SENTINEL_NODES = RedisUtils.SENTINEL_NODES;
	public static final String DEFAULT_CLIENT_NAME = "kete";
	public static final String SENTINEL_MASTER_ID = RedisUtils.SENTINEL_MASTER_ID;
	public static final int DEFAULT_COMMAND_TIMEOUT_SECONDS = 10;
	public static final int DEFAULT_CONNECTION_TIMEOUT_SECONDS = 10;
	public static final String COMMAND_TIMEOUT_SECONDS = "command-timeout-seconds";
	public static final String CONNECTION_TIMEOUT_SECONDS = "connection-timeout-seconds";

	private int port;
	private String host;
	private String mode;
	private int database;
	private String channel;
	private String username;
	private String password;
	private String clientName;
	private RedisURI redisUri;
	private boolean isClusterMode;
	private int commandTimeoutSeconds;
	private boolean isChannelTemplated;
	private ClientOptions clientOptions;
	private List<RedisURI> clusterNodeUris;
	private int connectionTimeoutSeconds;
	private ClusterClientOptions clusterClientOptions;

	@Override
	@SneakyThrows
	protected void doInitialize() {

		ValidationUtils.requireNonNull(configuration, "configuration is required");

		// mode (standalone, sentinel, cluster — default: standalone)

		mode = configuration.getString(MODE, RedisUtils.MODE_STANDALONE).trim().toLowerCase(Locale.ROOT);
		isClusterMode = mode.equals(RedisUtils.MODE_CLUSTER);

		// host (required for standalone, optional for sentinel/cluster)

		host = configuration.getString(HOST, "").trim();

		// channel

		channel = ValidationUtils.requireNonBlank(configuration.getString(CHANNEL, "").trim(), CHANNEL + " is required");

		// port

		port = ValidationUtils.requireValidPort(configuration.getInt(PORT, tls.isEnabled() ? DEFAULT_TLS_PORT : DEFAULT_PORT), PORT);

		// database

		database = ValidationUtils.requireNonNegative(configuration.getInt(DATABASE, DEFAULT_DATABASE), DATABASE + " must be non-negative");

		// username

		username = configuration.getString(USERNAME, "").trim();

		// password

		password = configuration.getString(PASSWORD, "").trim();

		// clientName

		clientName = configuration.getString(CLIENT_NAME, DEFAULT_CLIENT_NAME).trim();

		// connectionTimeoutSeconds

		connectionTimeoutSeconds = ValidationUtils.requireNonNegative(configuration.getInt(CONNECTION_TIMEOUT_SECONDS, DEFAULT_CONNECTION_TIMEOUT_SECONDS), CONNECTION_TIMEOUT_SECONDS + " must be non-negative");

		// commandTimeoutSeconds

		commandTimeoutSeconds = ValidationUtils.requireNonNegative(configuration.getInt(COMMAND_TIMEOUT_SECONDS, DEFAULT_COMMAND_TIMEOUT_SECONDS), COMMAND_TIMEOUT_SECONDS + " must be non-negative");

		// precomputed fields

		isChannelTemplated = TemplateUtils.containsTemplate(channel);

		// what the client connects with depends on the mode

		var settings = new RedisUtils.Settings(host, port, database, configuration.containsKey(DATABASE), username, password, clientName, commandTimeoutSeconds, connectionTimeoutSeconds);
		var material = RedisUtils.createClientMaterial(mode, settings, configuration, tls);

		redisUri = material.redisUri();
		clientOptions = material.clientOptions();
		clusterNodeUris = material.clusterNodeUris();
		clusterClientOptions = material.clusterClientOptions();
	}
}
