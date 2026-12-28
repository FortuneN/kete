package io.github.fortunen.kete.utils;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.apache.qpid.jms.JmsConnection;
import org.apache.qpid.jms.JmsConnectionFactory;
import org.apache.qpid.jms.JmsSession;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.TlsMaterial;
import jakarta.jms.Connection;
import jakarta.jms.Destination;
import jakarta.jms.JMSException;
import jakarta.jms.Message;
import jakarta.jms.MessageProducer;
import jakarta.jms.Session;
import lombok.SneakyThrows;

public final class Amqp1Utils {

	private Amqp1Utils() {}

	public static final int DEFAULT_TCP_PORT = 5672;
	public static final int DEFAULT_TLS_PORT = 5671;
	public static final int DEFAULT_WEB_SOCKETS_PORT = 443;
	public static final String TRANSPORT_AMQP = "amqp";
	public static final String TRANSPORT_WEB_SOCKETS = "amqp-web-sockets";

	public static String getScheme(String transportType, boolean isTlsEnabled) {

		if (TRANSPORT_WEB_SOCKETS.equals(transportType)) {
			return isTlsEnabled ? "amqpwss" : "amqpws";
		}

		return isTlsEnabled ? "amqps" : "amqp";
	}

	public static int getDefaultPort(String transportType, boolean isTlsEnabled) {

		if (TRANSPORT_WEB_SOCKETS.equals(transportType)) {
			return DEFAULT_WEB_SOCKETS_PORT;
		}

		return isTlsEnabled ? DEFAULT_TLS_PORT : DEFAULT_TCP_PORT;
	}

	// the timeouts are optional (null): Qpid then keeps its own

	public static String createUrl(String scheme, String host, int port, Integer idleTimeoutSeconds, Integer sendTimeoutSeconds) {

		ValidationUtils.requireNonBlank(scheme, "scheme is required");
		ValidationUtils.requireNonBlank(host, "host is required");

		var url = scheme + "://" + host + ":" + port;

		if (ValidationUtils.isNotNull(idleTimeoutSeconds)) {
			url = addOption(url, "amqp.idleTimeout", TimeUtils.toMillis(idleTimeoutSeconds));
		}

		if (ValidationUtils.isNotNull(sendTimeoutSeconds)) {
			url = addOption(url, "jms.sendTimeout", sendTimeoutSeconds * 1000L);
		}

		return url;
	}

	public static JmsConnectionFactory createConnectionFactory(String url, String username, String password, TlsMaterial tls) {

		ValidationUtils.requireNonBlank(url, "url is required");
		ValidationUtils.requireNonNull(tls, "tls is required");

		var connectionFactory = new JmsConnectionFactory(url);

		if (tls.isEnabled()) {
			connectionFactory.setSslContext(tls.getKeyStoreAndTrustStoreSSLContext());
			connectionFactory.setRemoteURI(addOption(url, "transport.verifyHost", tls.isVerifyHostname()));
		}

		if (ValidationUtils.isNotBlank(username)) {
			connectionFactory.setUsername(username);
		}

		if (ValidationUtils.isNotBlank(password)) {
			connectionFactory.setPassword(password);
		}

		return connectionFactory;
	}

	// the priority is optional (null)

	@SneakyThrows
	public static void configureProducer(MessageProducer producer, int deliveryMode, Integer priority, long timeToLiveSeconds) {

		ValidationUtils.requireNonNull(producer, "producer is required");

		if (ValidationUtils.isNotNull(priority)) {
			producer.setPriority(priority);
		}

		producer.setDeliveryMode(deliveryMode);
		producer.setTimeToLive(timeToLiveSeconds * 1000);
	}

	public static Destination createDestination(Session session, String name, boolean isQueue) throws JMSException {

		ValidationUtils.requireNonNull(session, "session is required");

		return isQueue ? session.createQueue(name) : session.createTopic(name);
	}

	// creates each destination once per session

	public static Destination getDestination(ConcurrentHashMap<String, Destination> cache, Session session, String name, boolean isQueue) {

		ValidationUtils.requireNonNull(cache, "cache is required");
		ValidationUtils.requireNonNull(session, "session is required");

		return cache.computeIfAbsent(name, key -> {
			try {
				return createDestination(session, key, isQueue);
			} catch (JMSException exception) {
				throw new RuntimeException(exception);
			}
		});
	}

	// the jakarta.jms API exposes no state, but the Qpid JMS implementation does (atomic flag reads); with no failover configured a dropped
	// connection is terminal, so probe the implementation when available and stay portable otherwise

	public static boolean isOpen(Connection connection, Session session) {

		ValidationUtils.requireNonNull(connection, "connection is required");
		ValidationUtils.requireNonNull(session, "session is required");

		if (connection instanceof JmsConnection jmsConnection && (jmsConnection.isClosed() || jmsConnection.isFailed() || !jmsConnection.isConnected())) {
			return false;
		}

		return !(session instanceof JmsSession jmsSession) || !jmsSession.isClosed();
	}

	@SneakyThrows
	public static Message createMessage(Session session, EventMessage message, Set<Map.Entry<String, String>> customHeaders) {

		ValidationUtils.requireNonNull(session, "session is required");
		ValidationUtils.requireNonNull(message, "message is required");
		ValidationUtils.requireNonNull(customHeaders, "customHeaders is required");

		var jmsMessage = session.createBytesMessage();

		jmsMessage.writeBytes(message.eventBody());

		for (var entry : customHeaders) {
			jmsMessage.setStringProperty(entry.getKey(), entry.getValue());
		}

		jmsMessage.setStringProperty(Constants.MESSAGE_HEADER_EVENT_KIND, message.kind());
		jmsMessage.setStringProperty(Constants.MESSAGE_HEADER_EVENT_TYPE, message.eventType());
		jmsMessage.setStringProperty(Constants.MESSAGE_HEADER_CONTENT_TYPE, message.contentType());

		return jmsMessage;
	}

	private static String addOption(String url, String name, Object value) {
		return url + (url.contains("?") ? "&" : "?") + name + "=" + value;
	}
}
