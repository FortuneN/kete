package io.github.fortunen.kete.utils;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.eclipse.paho.mqttv5.client.MqttClient;
import org.eclipse.paho.mqttv5.client.MqttConnectionOptions;
import org.eclipse.paho.mqttv5.client.persist.MemoryPersistence;
import org.eclipse.paho.mqttv5.common.MqttMessage;
import org.eclipse.paho.mqttv5.common.packet.MqttProperties;
import org.eclipse.paho.mqttv5.common.packet.UserProperty;
import org.slf4j.Logger;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.TlsMaterial;
import lombok.SneakyThrows;

public final class Mqtt5Utils {

	private Mqtt5Utils() {}

	public static final int MAX_RECEIVE_MAXIMUM = 65535;

	public static MqttConnectionOptions createConnectOptions(MqttUtils.Settings settings, TlsMaterial tls) {

		ValidationUtils.requireNonNull(settings, "settings is required");
		ValidationUtils.requireNonNull(tls, "tls is required");

		var options = new MqttConnectionOptions();

		options.setReceiveMaximum(settings.maxInflight());
		options.setConnectionTimeout(settings.connectionTimeoutSeconds());
		options.setAutomaticReconnect(true);

		if (settings.hasCleanSession()) {
			options.setCleanStart(settings.cleanSession());
		}

		if (settings.hasKeepAliveInterval()) {
			options.setKeepAliveInterval(settings.keepAliveIntervalSeconds());
		}

		if (ValidationUtils.isNotBlank(settings.username())) {
			options.setUserName(settings.username());
		}

		if (ValidationUtils.isNotBlank(settings.password())) {
			options.setPassword(settings.password().getBytes(StandardCharsets.UTF_8));
		}

		if (tls.isEnabled()) {
			options.setSocketFactory(tls.getKeyStoreAndTrustStoreSSLContext().getSocketFactory());
			options.setHttpsHostnameVerificationEnabled(tls.isVerifyHostname());
		}

		return options;
	}

	public static List<UserProperty> createStaticUserProperties(Set<Map.Entry<String, String>> customHeaders) {

		ValidationUtils.requireNonNull(customHeaders, "customHeaders is required");

		var userProperties = new ArrayList<UserProperty>();

		for (var entry : customHeaders) {
			userProperties.add(new UserProperty(entry.getKey(), entry.getValue()));
		}

		return userProperties;
	}

	@SneakyThrows
	public static MqttClient createClient(String url, String clientId) {
		return new MqttClient(url, clientId, new MemoryPersistence());
	}

	// without a limit Paho waits forever for a broker that accepts the connection but never answers

	@SneakyThrows
	public static void connect(MqttClient client, MqttConnectionOptions options, int connectionTimeoutSeconds) {

		ValidationUtils.requireNonNull(client, "client is required");

		client.setTimeToWait(MqttUtils.connectTimeToWaitMillis(connectionTimeoutSeconds));
		client.connect(options);
		client.setTimeToWait(MqttUtils.NO_TIME_LIMIT);
	}

	public static MqttMessage createMessage(EventMessage message, List<UserProperty> staticUserProperties, int qos, boolean retained) {

		ValidationUtils.requireNonNull(message, "message is required");
		ValidationUtils.requireNonNull(staticUserProperties, "staticUserProperties is required");

		var userProperties = new ArrayList<>(staticUserProperties);

		userProperties.add(new UserProperty(Constants.MESSAGE_HEADER_EVENT_KIND, message.kind()));
		userProperties.add(new UserProperty(Constants.MESSAGE_HEADER_EVENT_TYPE, message.eventType()));

		var properties = new MqttProperties();

		properties.setContentType(message.contentType());
		properties.setUserProperties(userProperties);

		var mqttMessage = new MqttMessage();

		mqttMessage.setQos(qos);
		mqttMessage.setProperties(properties);
		mqttMessage.setPayload(message.eventBody());
		mqttMessage.setRetained(retained);

		return mqttMessage;
	}

	public static void close(MqttClient client, Logger log) {

		ValidationUtils.requireNonNull(log, "log is required");

		if (ValidationUtils.isNull(client)) {
			return;
		}

		// an unfinished connection attempt has to be dropped as well, or close() refuses with CONNECT_IN_PROGRESS and the connection stays open

		try {
			client.disconnectForcibly(0, MqttUtils.DISCONNECT_TIMEOUT_MILLIS, client.isConnected());
		} catch (Exception exception) {
			log.warn("Failed to disconnect MQTT5 client: {}", exception.getMessage());
		}

		// force close: the non-forced close() throws CONNECT_IN_PROGRESS while the client is
		// auto-reconnecting, which is exactly when the pool culls and destroys this instance

		try {
			client.close(true);
		} catch (Exception exception) {
			log.warn("Failed to close MQTT5 client: {}", exception.getMessage());
		}
	}
}
