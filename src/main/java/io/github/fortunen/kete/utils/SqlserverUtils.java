package io.github.fortunen.kete.utils;

import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Collection;
import java.util.Map;
import java.util.Properties;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

import javax.net.SocketFactory;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.X509ExtendedTrustManager;

import com.microsoft.sqlserver.jdbc.SQLServerDriver;

import io.github.fortunen.kete.TlsMaterial;
import lombok.SneakyThrows;

public final class SqlserverUtils {

	private SqlserverUtils() {}

	public static final int CANCEL_GRACE_SECONDS = 5;
	public static final int HEALTH_PROBE_MILLISECONDS = 1;

	// the driver accepts no more: a longer time means this one

	public static final int MAX_CONNECTION_TIMEOUT_SECONDS = 65535;

	private static final String URL = "jdbc:sqlserver://";
	private static final SQLServerDriver DRIVER = createDriver();
	private static final Map<String, PendingConnection> PENDING_CONNECTIONS = new ConcurrentHashMap<>();

	// what every SQL Server destination needs to build its connection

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

	public record ConnectionMaterial(Properties properties, X509ExtendedTrustManager trustManager, boolean verifyHostname) {}

	// the connection together with its socket: the driver itself can only tell that the server is gone by sending it a query

	public record OpenConnection(Connection connection, Socket socket) implements AutoCloseable {

		@Override
		public void close() throws SQLException {
			connection.close();
		}
	}

	private record PendingConnection(ConnectionMaterial material, Queue<Socket> sockets) {}

	// the driver only takes the names of these two classes and a text, so they look up the connection being opened; it calls nothing but what they implement

	public static final class TrackingSocketFactory extends SocketFactory {

		private final Queue<Socket> sockets;

		public TrackingSocketFactory(String pendingConnectionId) {
			this(PENDING_CONNECTIONS.get(pendingConnectionId).sockets());
		}

		public TrackingSocketFactory(Queue<Socket> sockets) {
			this.sockets = sockets;
		}

		@Override
		public Socket createSocket() {

			var socket = new Socket();

			sockets.add(socket);

			return socket;
		}

		@Override
		public Socket createSocket(String host, int port) {
			throw new UnsupportedOperationException();
		}

		@Override
		public Socket createSocket(InetAddress host, int port) {
			throw new UnsupportedOperationException();
		}

		@Override
		public Socket createSocket(String host, int port, InetAddress localHost, int localPort) {
			throw new UnsupportedOperationException();
		}

		@Override
		public Socket createSocket(InetAddress host, int port, InetAddress localHost, int localPort) {
			throw new UnsupportedOperationException();
		}
	}

	public static final class ServerTrustManager extends X509ExtendedTrustManager {

		private final boolean verifyHostname;
		private final X509ExtendedTrustManager delegate;

		public ServerTrustManager(String pendingConnectionId) {
			this(PENDING_CONNECTIONS.get(pendingConnectionId).material());
		}

		public ServerTrustManager(ConnectionMaterial material) {
			delegate = material.trustManager();
			verifyHostname = material.verifyHostname();
		}

		@Override
		public void checkServerTrusted(X509Certificate[] chain, String authType, Socket socket) throws CertificateException {

			if (verifyHostname) {
				var sslSocket = (SSLSocket) socket;
				var parameters = sslSocket.getSSLParameters();
				parameters.setEndpointIdentificationAlgorithm("HTTPS");
				sslSocket.setSSLParameters(parameters);
			}

			delegate.checkServerTrusted(chain, authType, socket);
		}

		@Override
		public void checkServerTrusted(X509Certificate[] chain, String authType, SSLEngine engine) {
			throw new UnsupportedOperationException();
		}

		@Override
		public void checkServerTrusted(X509Certificate[] chain, String authType) {
			throw new UnsupportedOperationException();
		}

		@Override
		public void checkClientTrusted(X509Certificate[] chain, String authType, Socket socket) {
			throw new UnsupportedOperationException();
		}

		@Override
		public void checkClientTrusted(X509Certificate[] chain, String authType, SSLEngine engine) {
			throw new UnsupportedOperationException();
		}

		@Override
		public void checkClientTrusted(X509Certificate[] chain, String authType) {
			throw new UnsupportedOperationException();
		}

		@Override
		public X509Certificate[] getAcceptedIssuers() {
			return delegate.getAcceptedIssuers();
		}
	}

	public static ConnectionMaterial createConnectionMaterial(Settings settings, TlsMaterial tls) {

		ValidationUtils.requireNonNull(settings, "settings is required");
		ValidationUtils.requireNonNull(tls, "tls is required");

		var properties = new Properties();

		properties.setProperty("serverName", settings.host());
		properties.setProperty("user", settings.username());
		properties.setProperty("databaseName", settings.database());
		properties.setProperty("applicationName", settings.clientName());
		properties.setProperty("portNumber", String.valueOf(settings.port()));
		properties.setProperty("loginTimeout", String.valueOf(Math.min(settings.connectionTimeoutSeconds(), MAX_CONNECTION_TIMEOUT_SECONDS)));

		if (ValidationUtils.isNotBlank(settings.password())) {
			properties.setProperty("password", settings.password());
		}

		// the pool replaces a broken connection; the driver would open a second one behind its back

		properties.setProperty("connectRetryCount", "0");

		// the server gets the chance to cancel a statement first: it would still run after a dropped connection, and the retry would send the event twice

		properties.setProperty("socketTimeout", String.valueOf(settings.commandTimeoutSeconds() > 0 ? TimeUtils.toMillis((long) settings.commandTimeoutSeconds() + CANCEL_GRACE_SECONDS) : 0));

		// the driver keeps the socket of a connection to itself, and the health probe needs it

		properties.setProperty("socketFactoryClass", TrackingSocketFactory.class.getName());

		properties.setProperty("encrypt", String.valueOf(tls.isEnabled()));

		if (tls.isEnabled()) {
			properties.setProperty("sslProtocol", tls.getVersion());
			properties.setProperty("trustManagerClass", ServerTrustManager.class.getName());
		}

		var trustManager = tls.isEnabled() ? (X509ExtendedTrustManager) tls.getTrustManagerFactory().getTrustManagers()[0] : null;

		return new ConnectionMaterial(properties, trustManager, tls.isVerifyHostname());
	}

	@SneakyThrows
	public static OpenConnection connect(ConnectionMaterial material) {

		ValidationUtils.requireNonNull(material, "material is required");

		var properties = new Properties();
		var pendingConnectionId = UUID.randomUUID().toString();
		var pendingConnection = new PendingConnection(material, new ConcurrentLinkedQueue<>());

		properties.putAll(material.properties());
		properties.setProperty("socketFactoryConstructorArg", pendingConnectionId);
		properties.setProperty("trustManagerConstructorArg", pendingConnectionId);
		PENDING_CONNECTIONS.put(pendingConnectionId, pendingConnection);

		try {

			var connection = DRIVER.connect(URL, properties);

			return new OpenConnection(connection, findConnectedSocket(pendingConnection.sockets()));

		} finally {
			PENDING_CONNECTIONS.remove(pendingConnectionId);
		}
	}

	// a host with several addresses is tried at all of them at once; the driver has closed the sockets it does not use

	public static Socket findConnectedSocket(Collection<Socket> sockets) {

		ValidationUtils.requireNonNull(sockets, "sockets is required");

		return sockets.stream().filter(socket -> socket.isConnected() && !socket.isClosed()).findFirst().orElseThrow();
	}

	// the server sends nothing between two statements, so anything else than silence means that the connection is over

	public static boolean isOpen(OpenConnection connection) {

		ValidationUtils.requireNonNull(connection, "connection is required");

		var isSilent = false;
		var socket = connection.socket();

		try {

			var timeout = socket.getSoTimeout();

			socket.setSoTimeout(HEALTH_PROBE_MILLISECONDS);

			try {
				socket.getInputStream().read();
			} catch (SocketTimeoutException exception) {
				isSilent = true;
			}

			socket.setSoTimeout(timeout);

		} catch (IOException exception) {
			return false;
		}

		return isSilent;
	}

	@SneakyThrows
	public static void execute(OpenConnection connection, int timeoutSeconds, String sql, Object... parameters) {

		ValidationUtils.requireNonNull(connection, "connection is required");
		ValidationUtils.requireNonBlank(sql, "sql is required");

		try (var statement = connection.connection().prepareStatement(sql)) {

			statement.setQueryTimeout(timeoutSeconds);

			for (var i = 0; i < parameters.length; i++) {
				statement.setObject(i + 1, parameters[i]);
			}

			statement.execute();
		}
	}

	// the driver registers itself for every jdbc:sqlserver: address in the JVM, where other code in Keycloak could be handed KETE's copy of it

	@SneakyThrows
	private static SQLServerDriver createDriver() {

		var driver = new SQLServerDriver();

		if (SQLServerDriver.isRegistered()) {
			SQLServerDriver.deregister();
		}

		return driver;
	}
}
