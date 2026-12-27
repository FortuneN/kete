package io.github.fortunen.kete.destinations.amqp1;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import io.github.fortunen.kete.Component;
import io.github.fortunen.kete.Destination;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.Amqp1Utils;
import io.github.fortunen.kete.utils.TemplateUtils;
import io.github.fortunen.kete.utils.ValidationUtils;

import jakarta.jms.Connection;
import jakarta.jms.MessageProducer;
import jakarta.jms.Session;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.SneakyThrows;

@Data
@Component(name = "amqp-1")
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
public class Amqp1Destination extends Destination<Amqp1DestinationConfig> {

	private Session session;
	private Connection connection;
	private String queueOrTopicName;
	private MessageProducer producer;
	private boolean isDestinationIsQueue;
	private boolean isQueueOrTopicNameTemplated;
	private jakarta.jms.Destination jmsDestination;
	private Set<Map.Entry<String, String>> customHeadersEntrySet;
	private ConcurrentHashMap<String, jakarta.jms.Destination> destinationCache = new ConcurrentHashMap<>();

	@Override
	@SneakyThrows
	public void doInitialize() {

		ValidationUtils.requireNonNull(config, "config is required");

		queueOrTopicName = config.getQueueOrTopicName();
		isDestinationIsQueue = config.isDestinationIsQueue();
		customHeadersEntrySet = config.getCustomHeadersEntrySet();
		isQueueOrTopicNameTemplated = config.isQueueOrTopicNameTemplated();

		// verify connection

		connection = config.getConnectionFactory().createConnection();
		connection.start();

		session = connection.createSession(false, Session.AUTO_ACKNOWLEDGE);
		producer = session.createProducer(null);
		Amqp1Utils.configureProducer(producer, config.getDeliveryMode(), config.isHasPriority() ? config.getPriority() : null, config.getTimeToLiveSeconds());

		if (!isQueueOrTopicNameTemplated) {
			jmsDestination = Amqp1Utils.createDestination(session, queueOrTopicName, isDestinationIsQueue);
		}
	}

	@Override
	public boolean isHealthy() {
		return ValidationUtils.isNotNull(connection) && ValidationUtils.isNotNull(session) && ValidationUtils.isNotNull(producer) && Amqp1Utils.isOpen(connection, session);
	}

	@Override
	@SneakyThrows
	public void doSend(EventMessage message) {

		ValidationUtils.requireNonNull(message, "message is required");

		var actualQueueOrTopicName = isQueueOrTopicNameTemplated ? TemplateUtils.substitute(queueOrTopicName, message) : queueOrTopicName;
		var destination = isQueueOrTopicNameTemplated ? Amqp1Utils.getDestination(destinationCache, session, actualQueueOrTopicName, isDestinationIsQueue) : jmsDestination;

		producer.send(destination, Amqp1Utils.createMessage(session, message, customHeadersEntrySet));
	}

	@Override
	public void close() {
		destinationCache.clear();
		ValidationUtils.tryClose(producer, "producer");
		ValidationUtils.tryClose(session, "session");
		ValidationUtils.tryClose(connection, "connection");
	}
}
