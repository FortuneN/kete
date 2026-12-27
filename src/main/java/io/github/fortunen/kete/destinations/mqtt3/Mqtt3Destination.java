package io.github.fortunen.kete.destinations.mqtt3;

import org.eclipse.paho.client.mqttv3.MqttClient;

import io.github.fortunen.kete.Component;
import io.github.fortunen.kete.Destination;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.Mqtt3Utils;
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
@Component(name = "mqtt-3")
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
public class Mqtt3Destination extends Destination<Mqtt3DestinationConfig> {

	private int qos;
	private String topic;
	private boolean retained;
	private MqttClient client;
	private boolean isTopicTemplated;

	@Override
	@SneakyThrows
	public void doInitialize() {

		ValidationUtils.requireNonNull(config, "config is required");

		qos = config.getQos();
		topic = config.getTopic();
		retained = config.isRetained();
		isTopicTemplated = config.isTopicTemplated();
		client = Mqtt3Utils.createClient(config.getUrl(), MqttUtils.createClientId(config.getClientIdPrefix(), config.getClientIdCounter()));

		// verify connection

		Mqtt3Utils.connect(client, config.getConnectOptions(), config.getConnectionTimeoutSeconds());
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

		client.publish(actualTopic, Mqtt3Utils.createMessage(message.eventBody(), qos, retained));
	}

	@Override
	public void close() {
		Mqtt3Utils.close(client, log);
	}
}
