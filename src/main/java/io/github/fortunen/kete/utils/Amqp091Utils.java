package io.github.fortunen.kete.utils;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.TlsMaterial;
import lombok.SneakyThrows;

public final class Amqp091Utils {

	private Amqp091Utils() {}

	// null means not configured: the RabbitMQ client then keeps its own value

	public record Settings(String host, int port, String username, String password, String virtualHost, int requestedHeartbeatSeconds, int connectionTimeoutSeconds, int channelRpcTimeoutSeconds,
		Integer handshakeTimeoutSeconds, Boolean automaticRecoveryEnabled, Boolean topologyRecoveryEnabled, Integer networkRecoveryIntervalSeconds) {}

	public static ConnectionFactory createConnectionFactory(Settings settings, TlsMaterial tls) {

		ValidationUtils.requireNonNull(settings, "settings is required");
		ValidationUtils.requireNonNull(tls, "tls is required");

		var connectionFactory = new ConnectionFactory();

		connectionFactory.setHost(settings.host());
		connectionFactory.setPort(settings.port());
		connectionFactory.setRequestedHeartbeat(settings.requestedHeartbeatSeconds());
		connectionFactory.setConnectionTimeout(TimeUtils.toMillis(settings.connectionTimeoutSeconds()));
		connectionFactory.setChannelRpcTimeout(TimeUtils.toMillis(settings.channelRpcTimeoutSeconds()));

		if (ValidationUtils.isNotNull(settings.handshakeTimeoutSeconds())) {
			connectionFactory.setHandshakeTimeout(TimeUtils.toMillis(settings.handshakeTimeoutSeconds()));
		}

		if (ValidationUtils.isNotNull(settings.automaticRecoveryEnabled())) {
			connectionFactory.setAutomaticRecoveryEnabled(settings.automaticRecoveryEnabled());
		}

		if (ValidationUtils.isNotNull(settings.topologyRecoveryEnabled())) {
			connectionFactory.setTopologyRecoveryEnabled(settings.topologyRecoveryEnabled());
		}

		if (ValidationUtils.isNotNull(settings.networkRecoveryIntervalSeconds())) {
			connectionFactory.setNetworkRecoveryInterval(TimeUtils.toMillis(settings.networkRecoveryIntervalSeconds()));
		}

		if (ValidationUtils.isNotBlank(settings.username())) {
			connectionFactory.setUsername(settings.username());
		}

		if (ValidationUtils.isNotBlank(settings.password())) {
			connectionFactory.setPassword(settings.password());
		}

		if (ValidationUtils.isNotBlank(settings.virtualHost())) {
			connectionFactory.setVirtualHost(settings.virtualHost());
		}

		if (tls.isEnabled()) {

			var sslContext = tls.getKeyStoreAndTrustStoreSSLContext();

			connectionFactory.setSslContextFactory(name -> sslContext);
			connectionFactory.setSocketFactory(sslContext.getSocketFactory());

			if (tls.isVerifyHostname()) {
				connectionFactory.enableHostnameVerification();
			}
		}

		return connectionFactory;
	}

	public static Map<String, Object> createStaticHeaders(Set<Map.Entry<String, String>> customHeaders) {

		ValidationUtils.requireNonNull(customHeaders, "customHeaders is required");

		var headers = new HashMap<String, Object>();

		for (var entry : customHeaders) {
			headers.put(entry.getKey(), entry.getValue());
		}

		return headers;
	}

	public static boolean isOpen(Connection connection, Channel channel) {

		ValidationUtils.requireNonNull(connection, "connection is required");
		ValidationUtils.requireNonNull(channel, "channel is required");

		return connection.isOpen() && channel.isOpen();
	}

	// priority and expiration are optional (null)

	public static AMQP.BasicProperties createProperties(EventMessage message, Map<String, Object> staticHeaders, int deliveryMode, Integer priority, String expiration) {

		ValidationUtils.requireNonNull(message, "message is required");
		ValidationUtils.requireNonNull(staticHeaders, "staticHeaders is required");

		var headers = new HashMap<>(staticHeaders);

		headers.put(Constants.MESSAGE_HEADER_EVENT_KIND, message.kind());
		headers.put(Constants.MESSAGE_HEADER_EVENT_TYPE, message.eventType());

		return new AMQP.BasicProperties.Builder()
			.contentType(message.contentType())
			.headers(headers)
			.deliveryMode(deliveryMode)
			.priority(priority)
			.expiration(expiration)
			.build();
	}

	// without confirms a publish is fire-and-forget; this blocks until the broker acknowledges it and throws on a refusal or a timeout

	@SneakyThrows
	public static void waitForConfirm(Channel channel, long timeoutMillis) {

		ValidationUtils.requireNonNull(channel, "channel is required");

		channel.waitForConfirmsOrDie(timeoutMillis);
	}
}
