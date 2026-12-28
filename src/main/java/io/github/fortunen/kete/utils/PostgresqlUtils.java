package io.github.fortunen.kete.utils;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.net.ssl.SSLSocketFactory;

import org.postgresql.Driver;
import org.postgresql.PGConnection;
import org.postgresql.PGProperty;
import org.postgresql.ssl.WrappedFactory;

import io.github.fortunen.kete.TlsMaterial;
import lombok.SneakyThrows;

public final class PostgresqlUtils {

	private PostgresqlUtils() {}

	public static final int CANCEL_GRACE_SECONDS = 5;
	public static final int HEALTH_PROBE_MILLISECONDS = 1;

	// the driver counts in int milliseconds: a longer time means this one

	public static final int MAX_COMMAND_TIMEOUT_SECONDS = Integer.MAX_VALUE / 1000 - CANCEL_GRACE_SECONDS;

	private static final char NUL = '\0';
	private static final Driver DRIVER = createDriver();
	private static final char REPLACEMENT_CHARACTER = '\uFFFD';
	private static final String ESCAPED_REPLACEMENT_CHARACTER = "\\ufffd";
	private static final String SOCKET_FACTORY_ID = "kete.socket-factory-id";
	private static final Map<String, SSLSocketFactory> SOCKET_FACTORIES = new ConcurrentHashMap<>();

	// every escape sequence of a JSON text: a complete surrogate pair, a character jsonb refuses (group 1: NUL or a lone surrogate), or any other

	private static final Pattern JSON_ESCAPE = Pattern.compile("\\\\(?:u[dD][89abAB]\\p{XDigit}{2}\\\\u[dD][c-fC-F]\\p{XDigit}{2}|(u0000|u[dD][89a-fA-F]\\p{XDigit}{2})|.)");

	// what every PostgreSQL destination needs to build its connection

	public record Settings(String host, int port, String database, String username, String password, String clientName, int commandTimeoutSeconds, int connectionTimeoutSeconds) {

		public Settings {
			ValidationUtils.requireNonBlank(host, "host is required");
			ValidationUtils.requireNonBlank(database, "database is required");
			ValidationUtils.requireNonBlank(username, "username is required");
			ValidationUtils.requireNonNull(password, "password is required");
			ValidationUtils.requireNonNull(clientName, "clientName is required");
			ValidationUtils.requireNonNegative(commandTimeoutSeconds, "commandTimeoutSeconds must be non-negative");
			ValidationUtils.requireNonNegative(connectionTimeoutSeconds, "connectionTimeoutSeconds must be non-negative");
		}
	}

	public record ConnectionMaterial(String url, Properties properties, SSLSocketFactory socketFactory) {}

	// the driver only takes the name of a socket factory class, so this one looks up the factory of the connection being opened

	public static final class TlsSocketFactory extends WrappedFactory {

		public TlsSocketFactory(Properties properties) {
			factory = SOCKET_FACTORIES.get(properties.getProperty(SOCKET_FACTORY_ID));
		}
	}

	public static ConnectionMaterial createConnectionMaterial(Settings settings, TlsMaterial tls) {

		ValidationUtils.requireNonNull(settings, "settings is required");
		ValidationUtils.requireNonNull(tls, "tls is required");

		var properties = new Properties();

		PGProperty.USER.set(properties, settings.username());
		PGProperty.TCP_KEEP_ALIVE.set(properties, true);
		PGProperty.APPLICATION_NAME.set(properties, settings.clientName());
		PGProperty.LOGIN_TIMEOUT.set(properties, settings.connectionTimeoutSeconds());
		PGProperty.CONNECT_TIMEOUT.set(properties, settings.connectionTimeoutSeconds());

		if (ValidationUtils.isNotBlank(settings.password())) {
			PGProperty.PASSWORD.set(properties, settings.password());
		}

		// named prepared statements break behind a pooler such as PgBouncer, which hands each transaction to another server connection

		PGProperty.PREPARE_THRESHOLD.set(properties, 0);

		// the server gets the chance to cancel a statement first: it would still run after a dropped connection, and the retry would store the event twice

		PGProperty.SOCKET_TIMEOUT.set(properties, settings.commandTimeoutSeconds() > 0 ? Math.min(settings.commandTimeoutSeconds(), MAX_COMMAND_TIMEOUT_SECONDS) + CANCEL_GRACE_SECONDS : 0);

		PGProperty.SSL_MODE.set(properties, tls.isEnabled() ? "require" : "disable");

		if (tls.isEnabled()) {
			PGProperty.SSL_FACTORY.set(properties, TlsSocketFactory.class.getName());
		}

		var socketFactory = tls.isEnabled() ? (tls.isVerifyHostname() ? tls.getHostnameVerifyingSocketFactory() : tls.getKeyStoreAndTrustStoreSSLContext().getSocketFactory()) : null;
		var url = "jdbc:postgresql://" + settings.host() + ":" + settings.port() + "/" + URLEncoder.encode(settings.database(), StandardCharsets.UTF_8);

		return new ConnectionMaterial(url, properties, socketFactory);
	}

	@SneakyThrows
	public static Connection connect(ConnectionMaterial material) {

		ValidationUtils.requireNonNull(material, "material is required");

		if (ValidationUtils.isNull(material.socketFactory())) {
			return DRIVER.connect(material.url(), material.properties());
		}

		var properties = new Properties();
		var socketFactoryId = UUID.randomUUID().toString();

		properties.putAll(material.properties());
		properties.setProperty(SOCKET_FACTORY_ID, socketFactoryId);
		SOCKET_FACTORIES.put(socketFactoryId, material.socketFactory());

		try {
			return DRIVER.connect(material.url(), properties);
		} finally {
			SOCKET_FACTORIES.remove(socketFactoryId);
		}
	}

	// reads what the server has already sent, such as the notice of a shutdown or the end of the connection; the driver itself notices neither before the next statement

	public static boolean isOpen(Connection connection) {

		ValidationUtils.requireNonNull(connection, "connection is required");

		try {
			connection.unwrap(PGConnection.class).getNotifications(HEALTH_PROBE_MILLISECONDS);
			return true;
		} catch (SQLException exception) {
			return false;
		}
	}

	@SneakyThrows
	public static void execute(Connection connection, int timeoutSeconds, String sql, String... parameters) {

		ValidationUtils.requireNonNull(connection, "connection is required");
		ValidationUtils.requireNonBlank(sql, "sql is required");

		try (var statement = connection.prepareStatement(sql)) {

			statement.setQueryTimeout(timeoutSeconds);

			for (var i = 0; i < parameters.length; i++) {
				statement.setString(i + 1, parameters[i]);
			}

			statement.execute();
		}
	}

	// PostgreSQL has no way to store a NUL in a text

	public static String replaceInvalidCharacters(String text) {

		ValidationUtils.requireNonNull(text, "text is required");

		return text.replace(NUL, REPLACEMENT_CHARACTER);
	}

	// jsonb stores escaped characters as text, so it refuses a NUL and one half of a character that needs two

	public static String replaceInvalidJsonEscapes(String json) {

		ValidationUtils.requireNonNull(json, "json is required");

		return JSON_ESCAPE.matcher(json).replaceAll(match -> Matcher.quoteReplacement(ValidationUtils.isNull(match.group(1)) ? match.group() : ESCAPED_REPLACEMENT_CHARACTER));
	}

	// the driver registers itself for every jdbc:postgresql: address in the JVM, where other code in Keycloak could be handed KETE's copy of it

	@SneakyThrows
	private static Driver createDriver() {

		var driver = new Driver();

		if (Driver.isRegistered()) {
			Driver.deregister();
		}

		return driver;
	}
}
