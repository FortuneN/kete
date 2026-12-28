package io.github.fortunen.kete.destinations.postgresqlnotify;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;

import io.github.fortunen.kete.Component;
import io.github.fortunen.kete.Destination;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.PostgresqlUtils;
import io.github.fortunen.kete.utils.TemplateUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
@Component(name = "postgresql-notify")
public class PostgresqlNotifyDestination extends Destination<PostgresqlNotifyDestinationConfig> {

	public static final String SQL = "SELECT pg_notify(?, ?)";

	private String channel;
	private Connection connection;
	private int commandTimeoutSeconds;
	private boolean isChannelTemplated;

	@Override
	public void doInitialize() {

		ValidationUtils.requireNonNull(config, "config is required");

		channel = config.getChannel();
		isChannelTemplated = config.isChannelTemplated();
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

		var payload = encodePayload(message.eventBody());
		var actualChannel = isChannelTemplated ? TemplateUtils.substitute(channel, message) : channel;
		var body = PostgresqlUtils.replaceInvalidCharacters(new String(payload, StandardCharsets.UTF_8));

		PostgresqlUtils.execute(connection, commandTimeoutSeconds, SQL, actualChannel, body);
	}

	@Override
	public void doClose() {
		ValidationUtils.tryClose(connection, "connection");
	}
}
