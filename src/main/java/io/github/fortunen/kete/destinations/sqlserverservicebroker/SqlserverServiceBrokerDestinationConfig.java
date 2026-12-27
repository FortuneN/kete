package io.github.fortunen.kete.destinations.sqlserverservicebroker;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.DestinationConfig;
import io.github.fortunen.kete.utils.SqlserverUtils;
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
public class SqlserverServiceBrokerDestinationConfig extends DestinationConfig {

	public static final String HOST = "host";
	public static final String PORT = "port";
	public static final int DEFAULT_PORT = 1433;
	public static final String USERNAME = "username";
	public static final String PASSWORD = "password";
	public static final String CONTRACT = "contract";
	public static final String DATABASE = "database";
	public static final String TO_SERVICE = "to-service";
	public static final String CLIENT_NAME = "client-name";
	public static final String FROM_SERVICE = "from-service";
	public static final String MESSAGE_TYPE = "message-type";
	public static final String DEFAULT_CONTRACT = "DEFAULT";
	public static final String DEFAULT_MESSAGE_TYPE = "DEFAULT";
	public static final int DEFAULT_COMMAND_TIMEOUT_SECONDS = 10;
	public static final int DEFAULT_CONNECTION_TIMEOUT_SECONDS = 10;
	public static final String COMMAND_TIMEOUT_SECONDS = "command-timeout-seconds";
	public static final String CONNECTION_TIMEOUT_SECONDS = "connection-timeout-seconds";

	private int port;
	private String host;
	private String contract;
	private String database;
	private String username;
	private String password;
	private String toService;
	private String clientName;
	private String fromService;
	private String messageType;
	private int commandTimeoutSeconds;
	private boolean isToServiceTemplated;
	private int connectionTimeoutSeconds;
	private boolean isMessageTypeTemplated;
	private SqlserverUtils.ConnectionMaterial connectionMaterial;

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

		// fromService

		fromService = ValidationUtils.requireNonBlank(configuration.getString(FROM_SERVICE, "").trim(), FROM_SERVICE + " is required");

		// toService

		toService = ValidationUtils.requireNonBlank(configuration.getString(TO_SERVICE, "").trim(), TO_SERVICE + " is required");

		// contract

		contract = ValidationUtils.requireNonBlank(configuration.getString(CONTRACT, DEFAULT_CONTRACT).trim(), CONTRACT + " is required");

		// messageType

		messageType = ValidationUtils.requireNonBlank(configuration.getString(MESSAGE_TYPE, DEFAULT_MESSAGE_TYPE).trim(), MESSAGE_TYPE + " is required");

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

		isToServiceTemplated = TemplateUtils.containsTemplate(toService);
		isMessageTypeTemplated = TemplateUtils.containsTemplate(messageType);
		connectionMaterial = SqlserverUtils.createConnectionMaterial(new SqlserverUtils.Settings(host, port, database, username, password, clientName, commandTimeoutSeconds, connectionTimeoutSeconds), tls);
	}
}
