package io.github.fortunen.kete.destinations.redisstream;

import java.util.Map;
import java.util.Set;

import io.github.fortunen.kete.Component;
import io.github.fortunen.kete.Destination;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.RedisUtils;
import io.github.fortunen.kete.utils.TemplateUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import io.lettuce.core.RedisClient;
import io.lettuce.core.XAddArgs;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.api.sync.RedisCommands;
import io.lettuce.core.cluster.RedisClusterClient;
import io.lettuce.core.cluster.api.StatefulRedisClusterConnection;
import io.lettuce.core.cluster.api.sync.RedisAdvancedClusterCommands;
import io.lettuce.core.codec.StringCodec;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.SneakyThrows;

@Data
@NoArgsConstructor(force = true)
@Component(name = "redis-stream")
@EqualsAndHashCode(callSuper = true)
public class RedisStreamDestination extends Destination<RedisStreamDestinationConfig> {

	private String stream;
	private boolean isClusterMode;
	private XAddArgs staticXAddArgs;
	private boolean isStreamTemplated;
	private Set<Map.Entry<String, String>> customHeadersEntrySet;

	private RedisClient client;
	private RedisCommands<String, String> commands;
	private StatefulRedisConnection<String, String> connection;

	private RedisClusterClient clusterClient;
	private RedisAdvancedClusterCommands<String, String> clusterCommands;
	private StatefulRedisClusterConnection<String, String> clusterConnection;

	@Override
	@SneakyThrows
	public void doInitialize() {

		ValidationUtils.requireNonNull(config, "config is required");

		stream = config.getStream();
		isClusterMode = config.isClusterMode();
		staticXAddArgs = config.getStaticXAddArgs();
		isStreamTemplated = config.isStreamTemplated();
		customHeadersEntrySet = config.getCustomHeadersEntrySet();

		if (isClusterMode) {
			clusterClient = RedisUtils.createClusterClient(config.getClusterNodeUris(), config.getClusterClientOptions());
			clusterConnection = clusterClient.connect(StringCodec.UTF8);
			clusterCommands = clusterConnection.sync();
			RedisUtils.verifyClusterConnection(clusterCommands);
		} else {
			client = RedisUtils.createClient(config.getClientOptions());
			connection = client.connect(StringCodec.UTF8, config.getRedisUri());
			commands = connection.sync();
			RedisUtils.verifyConnection(commands);
		}
	}

	@Override
	public boolean isHealthy() {

		// standalone: tracks the netty channel (false while auto-reconnecting, true again on reconnect)
		// cluster: tracks only the default endpoint, not the slot-routed node connections

		if (isClusterMode) {
			return ValidationUtils.isNotNull(clusterConnection) && clusterConnection.isOpen();
		}

		return ValidationUtils.isNotNull(connection) && connection.isOpen();
	}

	@Override
	@SneakyThrows
	public void doSend(EventMessage message) {

		ValidationUtils.requireNonNull(message, "message is required");

		var actualStream = isStreamTemplated ? TemplateUtils.substitute(stream, message) : stream;
		var fields = RedisUtils.createStreamFields(message, customHeadersEntrySet);

		if (isClusterMode) {
			clusterCommands.xadd(actualStream, staticXAddArgs, fields);
		} else {
			commands.xadd(actualStream, staticXAddArgs, fields);
		}
	}

	@Override
	public void doClose() {
		ValidationUtils.tryClose(clusterConnection, "clusterConnection");
		ValidationUtils.tryClose(clusterClient, "clusterClient");
		ValidationUtils.tryClose(connection, "connection");
		ValidationUtils.tryClose(client, "client");
	}
}
