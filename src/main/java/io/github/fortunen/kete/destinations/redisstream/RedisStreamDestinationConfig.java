package io.github.fortunen.kete.destinations.redisstream;

import io.github.fortunen.kete.utils.RedisUtils;
import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.DestinationConfig;
import io.github.fortunen.kete.utils.TemplateUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import io.lettuce.core.ClientOptions;
import io.lettuce.core.RedisURI;
import io.lettuce.core.XAddArgs;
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
public class RedisStreamDestinationConfig extends DestinationConfig {

	public static final String HOST = "host";
	public static final String PORT = "port";
	public static final String MODE = "mode";
	public static final int DEFAULT_PORT = 6379;
	public static final String STREAM = "stream";
	public static final long DEFAULT_MAX_LEN = 0;
	public static final int DEFAULT_DATABASE = 0;
	public static final String MAX_LEN = "max-len";
	public static final int DEFAULT_TLS_PORT = 6380;
	public static final String USERNAME = "username";
	public static final String PASSWORD = "password";
	public static final String DATABASE = "database";
	public static final String CLIENT_NAME = "client-name";
	public static final String CLUSTER_NODES = RedisUtils.CLUSTER_NODES;
	public static final String SENTINEL_NODES = RedisUtils.SENTINEL_NODES;
	public static final String SENTINEL_MASTER_ID = RedisUtils.SENTINEL_MASTER_ID;
	public static final int DEFAULT_COMMAND_TIMEOUT_SECONDS = 10;
	public static final boolean DEFAULT_APPROXIMATE_TRIMMING = true;
	public static final int DEFAULT_CONNECTION_TIMEOUT_SECONDS = 10;
	public static final String APPROXIMATE_TRIMMING = "approximate-trimming";
	public static final String COMMAND_TIMEOUT_SECONDS = "command-timeout-seconds";
	public static final String CONNECTION_TIMEOUT_SECONDS = "connection-timeout-seconds";

	private int port;
	private String host;
	private String mode;
	private long maxLen;
	private int database;
	private String stream;
	private String username;
	private String password;
	private String clientName;
	private boolean isClusterMode;
	private RedisURI redisUri;
	private XAddArgs staticXAddArgs;
	private boolean isStreamTemplated;
	private int commandTimeoutSeconds;
	private boolean approximateTrimming;
	private ClientOptions clientOptions;
	private int connectionTimeoutSeconds;
	private List<RedisURI> clusterNodeUris;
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

		// stream

		stream = ValidationUtils.requireNonBlank(configuration.getString(STREAM, "").trim(), STREAM + " is required");

		// port

		port = ValidationUtils.requireValidPort(configuration.getInt(PORT, tls.isEnabled() ? DEFAULT_TLS_PORT : DEFAULT_PORT), PORT);

		// maxLen

		maxLen = ValidationUtils.requireNonNegative(configuration.getLong(MAX_LEN, DEFAULT_MAX_LEN), MAX_LEN + " must be non-negative");

		// approximateTrimming

		approximateTrimming = configuration.getBoolean(APPROXIMATE_TRIMMING, DEFAULT_APPROXIMATE_TRIMMING);

		// database

		database = ValidationUtils.requireNonNegative(configuration.getInt(DATABASE, DEFAULT_DATABASE), DATABASE + " must be non-negative");

		// username

		username = configuration.getString(USERNAME, "").trim();

		// password

		password = configuration.getString(PASSWORD, "").trim();

		// clientName

		clientName = configuration.getString(CLIENT_NAME, Constants.ID).trim();

		// connectionTimeoutSeconds

		connectionTimeoutSeconds = ValidationUtils.requireNonNegative(configuration.getInt(CONNECTION_TIMEOUT_SECONDS, DEFAULT_CONNECTION_TIMEOUT_SECONDS), CONNECTION_TIMEOUT_SECONDS + " must be non-negative");

		// commandTimeoutSeconds

		commandTimeoutSeconds = ValidationUtils.requireNonNegative(configuration.getInt(COMMAND_TIMEOUT_SECONDS, DEFAULT_COMMAND_TIMEOUT_SECONDS), COMMAND_TIMEOUT_SECONDS + " must be non-negative");

		// precomputed fields

		isStreamTemplated = TemplateUtils.containsTemplate(stream);
		staticXAddArgs = RedisUtils.createXAddArgs(maxLen, approximateTrimming);

		// what the client connects with depends on the mode

		var settings = new RedisUtils.Settings(host, port, database, configuration.containsKey(DATABASE), username, password, clientName, commandTimeoutSeconds, connectionTimeoutSeconds);
		var material = RedisUtils.createClientMaterial(mode, settings, configuration, tls);

		redisUri = material.redisUri();
		clientOptions = material.clientOptions();
		clusterNodeUris = material.clusterNodeUris();
		clusterClientOptions = material.clusterClientOptions();
	}
}
