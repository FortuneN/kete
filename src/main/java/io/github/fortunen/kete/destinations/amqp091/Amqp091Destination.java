package io.github.fortunen.kete.destinations.amqp091;

import java.util.Map;

import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;

import io.github.fortunen.kete.Component;
import io.github.fortunen.kete.Destination;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.Amqp091Utils;
import io.github.fortunen.kete.utils.TemplateUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.SneakyThrows;

@Data
@Component(name = "amqp-0.9.1")
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
public class Amqp091Destination extends Destination<Amqp091DestinationConfig> {

	private int priority;
	private Channel channel;
	private String exchange;
	private int deliveryMode;
	private String routingKey;
	private Connection connection;
	private boolean hasPriority;
	private boolean publisherConfirms;
	private long confirmTimeoutMillis;
	private String timeToLiveExpiration;
	private boolean isExchangeTemplated;
	private boolean isRoutingKeyTemplated;
	private Map<String, Object> staticHeaders;

	@Override
	@SneakyThrows
	public void doInitialize() {

		ValidationUtils.requireNonNull(config, "config is required");

		exchange = config.getExchange();
		priority = config.getPriority();
		routingKey = config.getRoutingKey();
		deliveryMode = config.getDeliveryMode();
		hasPriority = config.isHasPriority();
		staticHeaders = config.getStaticHeaders();
		isExchangeTemplated = config.isExchangeTemplated();
		isRoutingKeyTemplated = config.isRoutingKeyTemplated();
		timeToLiveExpiration = config.getTimeToLiveExpiration();
		publisherConfirms = config.isPublisherConfirms();
		confirmTimeoutMillis = config.getConfirmTimeoutSeconds() * 1000L;

		// verify connection

		connection = config.getConnectionFactory().newConnection();
		channel = connection.createChannel();

		if (publisherConfirms) {
			channel.confirmSelect();
		}
	}

	@Override
	public boolean isHealthy() {
		return ValidationUtils.isNotNull(connection) && ValidationUtils.isNotNull(channel) && Amqp091Utils.isOpen(connection, channel);
	}

	@Override
	@SneakyThrows
	public void doSend(EventMessage message) {

		ValidationUtils.requireNonNull(message, "message is required");

		var actualExchange = isExchangeTemplated ? TemplateUtils.substitute(exchange, message) : exchange;
		var actualRoutingKey = isRoutingKeyTemplated ? TemplateUtils.substitute(routingKey, message) : routingKey;
		var properties = Amqp091Utils.createProperties(message, staticHeaders, deliveryMode, hasPriority ? priority : null, timeToLiveExpiration);

		channel.basicPublish(actualExchange, actualRoutingKey, properties, message.eventBody());

		if (publisherConfirms) {
			Amqp091Utils.waitForConfirm(channel, confirmTimeoutMillis);
		}
	}

	@Override
	public void close() {
		ValidationUtils.tryClose(channel, "channel");
		ValidationUtils.tryClose(connection, "connection");
	}
}
