package io.github.fortunen.kete.destinations.postgresqlpgmq;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.util.HashMap;
import java.util.Map;

import io.github.fortunen.kete.Component;
import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.Destination;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.JsonUtils;
import io.github.fortunen.kete.utils.PostgresqlUtils;
import io.github.fortunen.kete.utils.TemplateUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
@Component(name = "postgresql-pgmq")
public class PostgresqlPgmqDestination extends Destination<PostgresqlPgmqDestinationConfig> {

	public static final String SQL = "SELECT pgmq.send(?, ?::jsonb, ?::jsonb)";

	private String queue;
	private Connection connection;
	private boolean isQueueTemplated;
	private int commandTimeoutSeconds;
	private Map<String, String> customHeaders;

	@Override
	public void doInitialize() {

		ValidationUtils.requireNonNull(config, "config is required");

		queue = config.getQueue();
		customHeaders = config.getCustomHeaders();
		isQueueTemplated = config.isQueueTemplated();
		commandTimeoutSeconds = config.getCommandTimeoutSeconds();
		connection = PostgresqlUtils.connect(config.getConnectionMaterial());
	}

	@Override
	public boolean isHealthy() {
		return ValidationUtils.isNotNull(connection) && PostgresqlUtils.isOpen(connection);
	}

	@Override
	public void doSend(EventMessage message) {

		ValidationUtils.requireNonNull(message, "message is required");

		var actualQueue = isQueueTemplated ? TemplateUtils.substitute(queue, message) : queue;
		var body = PostgresqlUtils.replaceInvalidJsonEscapes(new String(message.eventBody(), StandardCharsets.UTF_8));

		// built-in KETE headers always win on key conflict

		var headers = new HashMap<>(customHeaders);

		headers.put(Constants.MESSAGE_HEADER_EVENT_KIND, message.kind());
		headers.put(Constants.MESSAGE_HEADER_EVENT_TYPE, message.eventType());
		headers.put(Constants.MESSAGE_HEADER_CONTENT_TYPE, message.contentType());

		PostgresqlUtils.execute(connection, commandTimeoutSeconds, SQL, actualQueue, body, JsonUtils.toJson(headers));
	}

	@Override
	public void doClose() {
		ValidationUtils.tryClose(connection, "connection");
	}
}
