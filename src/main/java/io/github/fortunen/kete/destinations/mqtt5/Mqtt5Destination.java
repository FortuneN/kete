package io.github.fortunen.kete.destinations.mqtt5;

import java.util.ArrayList;
import java.util.List;

import org.eclipse.paho.mqttv5.client.MqttClient;
import org.eclipse.paho.mqttv5.client.persist.MemoryPersistence;
import org.eclipse.paho.mqttv5.common.MqttMessage;
import org.eclipse.paho.mqttv5.common.packet.MqttProperties;
import org.eclipse.paho.mqttv5.common.packet.UserProperty;

import io.github.fortunen.kete.Component;
import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.Destination;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.MqttUtils;
import io.github.fortunen.kete.utils.TemplateUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;

@Data
@Slf4j
@Component(name = "mqtt-5")
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
public class Mqtt5Destination extends Destination<Mqtt5DestinationConfig> {

	// Paho treats a zero disconnect timeout as "wait forever", which only ends when the keep-alive timer trips (two minutes)

	public static final long DISCONNECT_TIMEOUT_MILLIS = 1000;

	private int qos;
	private String topic;
	private boolean retained;
	private MqttClient client;
	private boolean isTopicTemplated;
	private List<UserProperty> staticUserProperties;

	@Override
	@SneakyThrows
	public void doInitialize() {

		ValidationUtils.requireNonNull(config, "config is required");

		var clientId = config.getClientIdPrefix() + "-" + config.getClientIdCounter().incrementAndGet();

		qos = config.getQos();
		topic = config.getTopic();
		retained = config.isRetained();
		isTopicTemplated = config.isTopicTemplated();
		staticUserProperties = config.getStaticUserProperties();
		client = new MqttClient(config.getUrl(), clientId, new MemoryPersistence());

		// verify connection: without a limit Paho waits forever for a broker that accepts the connection but never answers

		client.setTimeToWait(MqttUtils.connectTimeToWaitMillis(config.getConnectionTimeoutSeconds()));
		client.connect(config.getConnectOptions());
		client.setTimeToWait(MqttUtils.NO_TIME_LIMIT);
	}

	@Override
	public boolean isHealthy() {
		return ValidationUtils.isNotNull(client) && client.isConnected();
	}

	@Override
	@SneakyThrows
	public void doSend(EventMessage message) {

		ValidationUtils.requireNonNull(message, "message is required");

		// actualTopic

		var actualTopic = isTopicTemplated ? TemplateUtils.substitute(topic, message) : topic;

		// userProperties (start from precomputed static list, add per-message KETE headers)

		var userProperties = new ArrayList<>(staticUserProperties);

		userProperties.add(new UserProperty(Constants.MESSAGE_HEADER_EVENT_KIND, message.kind()));
		userProperties.add(new UserProperty(Constants.MESSAGE_HEADER_EVENT_TYPE, message.eventType()));

		// properties

		var properties = new MqttProperties();

		properties.setContentType(message.contentType());
		properties.setUserProperties(userProperties);

		// mqttMessage

		var mqttMessage = new MqttMessage();

		mqttMessage.setQos(qos);
		mqttMessage.setProperties(properties);
		mqttMessage.setPayload(message.eventBody());
		mqttMessage.setRetained(retained);

		// publish

		client.publish(actualTopic, mqttMessage);
	}

	@Override
	@SneakyThrows
	public void close() {

		if (ValidationUtils.isNull(client)) {
			return;
		}

		// an unfinished connection attempt has to be dropped as well, or close() refuses with CONNECT_IN_PROGRESS and the connection stays open

		try {
			client.disconnectForcibly(0, DISCONNECT_TIMEOUT_MILLIS, client.isConnected());
		} catch (Exception e) {
			log.warn("Failed to disconnect MQTT5 client: {}", e.getMessage());
		}

		// force close: the non-forced close() throws CONNECT_IN_PROGRESS while the client is
		// auto-reconnecting, which is exactly when the pool culls and destroys this instance

		try {
			client.close(true);
		} catch (Exception e) {
			log.warn("Failed to close MQTT5 client: {}", e.getMessage());
		}
	}
}
