package io.github.fortunen.kete.destinations.postgresqlnotify;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.DestinationConfig;
import io.github.fortunen.kete.utils.PostgresqlUtils;
import io.github.fortunen.kete.utils.TemplateUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true, exclude = {"password", "connectionMaterial"})
public class PostgresqlNotifyDestinationConfig extends DestinationConfig {

	public static final String HOST = "host";
	public static final String PORT = "port";
	public static final int DEFAULT_PORT = 5432;
	public static final String CHANNEL = "channel";
	public static final String USERNAME = "username";
	public static final String PASSWORD = "password";
	public static final String DATABASE = "database";
	public static final String CLIENT_NAME = "client-name";
	public static final int DEFAULT_COMMAND_TIMEOUT_SECONDS = 10;
	public static final int DEFAULT_CONNECTION_TIMEOUT_SECONDS = 10;
	public static final String COMMAND_TIMEOUT_SECONDS = "command-timeout-seconds";
	public static final String CONNECTION_TIMEOUT_SECONDS = "connection-timeout-seconds";

	private int port;
	private String host;
	private String channel;
	private String database;
	private String username;
	private String password;
	private String clientName;
	private boolean isChannelTemplated;
	private int commandTimeoutSeconds;
	private int connectionTimeoutSeconds;
	private PostgresqlUtils.ConnectionMaterial connectionMaterial;

	@Override
	protected void doInitialize() {

		ValidationUtils.requireNonNull(configuration, "configuration is required");

		// host

		host = ValidationUtils.requireNonBlank(configuration.getString(HOST, "").trim(), HOST + " is required");

		// port

		port = configuration.getInt(PORT, DEFAULT_PORT);

		ValidationUtils.requireValidPort(port, PORT);

		// database

		database = ValidationUtils.requireNonBlank(configuration.getString(DATABASE, "").trim(), DATABASE + " is required");

		// channel

		channel = ValidationUtils.requireNonBlank(configuration.getString(CHANNEL, "").trim(), CHANNEL + " is required");

		// username

		username = ValidationUtils.requireNonBlank(configuration.getString(USERNAME, "").trim(), USERNAME + " is required");

		// password

		password = configuration.getString(PASSWORD, "").trim();

		// clientName

		clientName = configuration.getString(CLIENT_NAME, Constants.ID).trim();

		// connectionTimeoutSeconds

		connectionTimeoutSeconds = ValidationUtils.requireNonNegative(configuration.getInt(CONNECTION_TIMEOUT_SECONDS, DEFAULT_CONNECTION_TIMEOUT_SECONDS), CONNECTION_TIMEOUT_SECONDS + " must be non-negative");

		// commandTimeoutSeconds

		commandTimeoutSeconds = ValidationUtils.requireNonNegative(configuration.getInt(COMMAND_TIMEOUT_SECONDS, DEFAULT_COMMAND_TIMEOUT_SECONDS), COMMAND_TIMEOUT_SECONDS + " must be non-negative");

		// precomputed fields

		isChannelTemplated = TemplateUtils.containsTemplate(channel);
		connectionMaterial = PostgresqlUtils.createConnectionMaterial(new PostgresqlUtils.Settings(host, port, database, username, password, clientName, commandTimeoutSeconds, connectionTimeoutSeconds), tls);
	}
}
