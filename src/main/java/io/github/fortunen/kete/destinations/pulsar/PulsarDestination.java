package io.github.fortunen.kete.destinations.pulsar;

import java.util.Set;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

import org.apache.pulsar.client.api.CompressionType;
import org.apache.pulsar.client.api.Producer;
import org.apache.pulsar.client.api.ProducerBuilder;
import org.apache.pulsar.client.api.PulsarClient;
import org.apache.pulsar.client.api.PulsarClientException.AuthorizationException;
import org.apache.pulsar.client.api.PulsarClientException.NotFoundException;
import org.apache.pulsar.client.api.PulsarClientException.ProducerBusyException;
import org.apache.pulsar.client.api.PulsarClientException.TopicDoesNotExistException;

import io.github.fortunen.kete.Component;
import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.Destination;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.TemplateUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.SneakyThrows;

@Data
@Component(name = "pulsar")
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
public class PulsarDestination extends Destination<PulsarDestinationConfig> {

	private String topic;
	private PulsarClient client;
	private String producerName;
	private int maxPendingMessages;
	private int sendTimeoutSeconds;
	private boolean hasSendTimeout;
	private boolean hasProducerName;
	private int batchingMaxMessages;
	private boolean hasBatchingMaxMessages;
	private boolean batchingEnabled;
	private boolean isTopicTemplated;
	private boolean blockIfQueueFull;
	private long batchingMaxPublishDelay;
	private CompressionType compressionType;
	private Producer<byte[]> defaultProducer;
	private TimeUnit batchingMaxPublishDelayUnit;
	private Set<Map.Entry<String, String>> customHeadersEntrySet;
	private ConcurrentHashMap<String, Producer<byte[]>> producerCache = new ConcurrentHashMap<>();

	@Override
	@SneakyThrows
	public void doInitialize() {

		ValidationUtils.requireNonNull(config, "config is required");

		// fields

		topic = config.getTopic();
		producerName = config.getProducerName();
		client = config.getClientBuilder().build();
		isTopicTemplated = config.isTopicTemplated();
		hasProducerName = config.isHasProducerName();
		compressionType = config.getCompressionType();
		blockIfQueueFull = config.isBlockIfQueueFull();
		hasSendTimeout = config.isHasSendTimeout();
		sendTimeoutSeconds = config.getSendTimeoutSeconds();
		maxPendingMessages = config.getMaxPendingMessages();
		hasBatchingMaxMessages = config.isHasBatchingMaxMessages();
		batchingEnabled = config.isBatchingEnabled();
		batchingMaxMessages = config.getBatchingMaxMessages();
		customHeadersEntrySet = config.getCustomHeadersEntrySet();
		batchingMaxPublishDelay = config.getBatchingMaxPublishDelay();
		batchingMaxPublishDelayUnit = config.getBatchingMaxPublishDelayUnit();

		if (!isTopicTemplated) {
			defaultProducer = createProducer(topic);
		}

		// verify connection

		verifyConnection();
	}

	@SneakyThrows
	private void verifyConnection() {

		// a templated topic is only known per event: ask about a stand-in name, any answer about it proves the connection

		var verifiedTopic = isTopicTemplated ? TemplateUtils.replacePlaceholders(topic, Constants.ID) : topic;

		try {
			client.getPartitionsForTopic(verifiedTopic, true).get(config.getOperationTimeoutSeconds(), TimeUnit.SECONDS);
		} catch (ExecutionException exception) {
			if (!isTopicTemplated || !isAnswerAboutTopic(exception.getCause())) {
				throw exception;
			}
		}
	}

	private static boolean isAnswerAboutTopic(Throwable cause) {
		return cause instanceof TopicDoesNotExistException || cause instanceof NotFoundException || cause instanceof AuthorizationException;
	}

	@Override
	public boolean isHealthy() {

		// templated mode creates per-topic producers on demand in doSend

		if (isTopicTemplated) {
			return true;
		}

		return ValidationUtils.isNotNull(defaultProducer) && defaultProducer.isConnected();
	}

	@Override
	@SneakyThrows
	public void doSend(EventMessage message) {

		ValidationUtils.requireNonNull(message, "message is required");

		// producer

		var actualTopic = isTopicTemplated ? TemplateUtils.substitute(topic, message) : topic;

		var producer = isTopicTemplated ? producerCache.computeIfAbsent(actualTopic, this::createProducer) : defaultProducer;

		// message builder

		var messageBuilder = producer.newMessage()
			.value(message.eventBody())
			.key(message.eventType());

		// headers

		for (var entry : customHeadersEntrySet) {
			messageBuilder.property(entry.getKey(), entry.getValue());
		}

		messageBuilder
			.property(Constants.MESSAGE_HEADER_EVENT_KIND, message.kind())
			.property(Constants.MESSAGE_HEADER_EVENT_TYPE, message.eventType())
			.property(Constants.MESSAGE_HEADER_CONTENT_TYPE, message.contentType());

		// send

		messageBuilder.send();
	}

	@SneakyThrows
	private Producer<byte[]> createProducer(String topicName) {

		if (!hasProducerName) {
			return createProducerBuilder(topicName).create();
		}

		// Pulsar accepts a name once per topic: when another connection of this route, or another Keycloak node, holds it, add a unique ending

		try {
			return createProducerBuilder(topicName).producerName(producerName).create();
		} catch (ProducerBusyException exception) {
			return createProducerBuilder(topicName).producerName(producerName + "-" + UUID.randomUUID()).create();
		}
	}

	private ProducerBuilder<byte[]> createProducerBuilder(String topicName) {

		var producerBuilder = client.newProducer()
			.topic(topicName)
			.compressionType(compressionType)
			.enableBatching(batchingEnabled)
			.blockIfQueueFull(blockIfQueueFull)
			.maxPendingMessages(maxPendingMessages)
			.batchingMaxPublishDelay(batchingMaxPublishDelay, batchingMaxPublishDelayUnit);

		if (hasSendTimeout) {
			producerBuilder.sendTimeout(sendTimeoutSeconds, TimeUnit.SECONDS);
		}

		if (hasBatchingMaxMessages) {
			producerBuilder.batchingMaxMessages(batchingMaxMessages);
		}

		return producerBuilder;
	}

	@Override
	@SneakyThrows
	public void close() {
		ValidationUtils.tryClose(defaultProducer, "producer");
		producerCache.forEach((topic, producer) -> ValidationUtils.tryClose(producer, "producer for " + topic));
		producerCache.clear();
		ValidationUtils.tryClose(client, "client");
	}
}
