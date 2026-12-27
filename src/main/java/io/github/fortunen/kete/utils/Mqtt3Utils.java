package io.github.fortunen.kete.utils;

import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;
import org.slf4j.Logger;

import io.github.fortunen.kete.TlsMaterial;
import lombok.SneakyThrows;

public final class Mqtt3Utils {

	private Mqtt3Utils() {}

	public static MqttConnectOptions createConnectOptions(MqttUtils.Settings settings, TlsMaterial tls) {

		ValidationUtils.requireNonNull(settings, "settings is required");
		ValidationUtils.requireNonNull(tls, "tls is required");

		var options = new MqttConnectOptions();

		options.setMaxInflight(settings.maxInflight());
		options.setConnectionTimeout(settings.connectionTimeoutSeconds());
		options.setAutomaticReconnect(true);

		if (settings.hasCleanSession()) {
			options.setCleanSession(settings.cleanSession());
		}

		if (settings.hasKeepAliveInterval()) {
			options.setKeepAliveInterval(settings.keepAliveIntervalSeconds());
		}

		if (ValidationUtils.isNotBlank(settings.username())) {
			options.setUserName(settings.username());
		}

		if (ValidationUtils.isNotBlank(settings.password())) {
			options.setPassword(settings.password().toCharArray());
		}

		if (tls.isEnabled()) {
			options.setSocketFactory(tls.getKeyStoreAndTrustStoreSSLContext().getSocketFactory());
			options.setHttpsHostnameVerificationEnabled(tls.isVerifyHostname());
		}

		return options;
	}

	@SneakyThrows
	public static MqttClient createClient(String url, String clientId) {
		return new MqttClient(url, clientId, new MemoryPersistence());
	}

	// without a limit Paho waits forever for a broker that accepts the connection but never answers

	@SneakyThrows
	public static void connect(MqttClient client, MqttConnectOptions options, int connectionTimeoutSeconds) {

		ValidationUtils.requireNonNull(client, "client is required");

		client.setTimeToWait(MqttUtils.connectTimeToWaitMillis(connectionTimeoutSeconds));
		client.connect(options);
		client.setTimeToWait(MqttUtils.NO_TIME_LIMIT);
	}

	public static MqttMessage createMessage(byte[] payload, int qos, boolean retained) {

		var message = new MqttMessage();

		message.setQos(qos);
		message.setRetained(retained);
		message.setPayload(payload);

		return message;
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
			log.warn("Failed to disconnect MQTT3 client: {}", exception.getMessage());
		}

		// force close: the non-forced close() throws CONNECT_IN_PROGRESS while the client is
		// auto-reconnecting, which is exactly when the pool culls and destroys this instance

		try {
			client.close(true);
		} catch (Exception exception) {
			log.warn("Failed to close MQTT3 client: {}", exception.getMessage());
		}
	}
}
