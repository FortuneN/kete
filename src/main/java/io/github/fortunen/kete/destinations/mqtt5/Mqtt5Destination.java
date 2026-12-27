package io.github.fortunen.kete.destinations.mqtt5;

import java.util.List;

import org.eclipse.paho.mqttv5.client.MqttClient;
import org.eclipse.paho.mqttv5.common.packet.UserProperty;

import io.github.fortunen.kete.Component;
import io.github.fortunen.kete.Destination;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.Mqtt5Utils;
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

		qos = config.getQos();
		topic = config.getTopic();
		retained = config.isRetained();
		isTopicTemplated = config.isTopicTemplated();
		staticUserProperties = config.getStaticUserProperties();
		client = Mqtt5Utils.createClient(config.getUrl(), MqttUtils.createClientId(config.getClientIdPrefix(), config.getClientIdCounter()));

		// verify connection

		Mqtt5Utils.connect(client, config.getConnectOptions(), config.getConnectionTimeoutSeconds());
	}

	@Override
	public boolean isHealthy() {
		return ValidationUtils.isNotNull(client) && client.isConnected();
	}

	@Override
	@SneakyThrows
	public void doSend(EventMessage message) {

		ValidationUtils.requireNonNull(message, "message is required");

		var actualTopic = isTopicTemplated ? TemplateUtils.substitute(topic, message) : topic;

		client.publish(actualTopic, Mqtt5Utils.createMessage(message, staticUserProperties, qos, retained));
	}

	@Override
	public void close() {
		Mqtt5Utils.close(client, log);
	}
}
