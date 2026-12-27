package io.github.fortunen.kete.destinations.pulsar;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.apache.pulsar.client.api.Producer;
import org.apache.pulsar.client.api.PulsarClient;

import io.github.fortunen.kete.Component;
import io.github.fortunen.kete.Destination;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.PulsarUtils;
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
	private boolean isTopicTemplated;
	private Producer<byte[]> defaultProducer;
	private PulsarUtils.ProducerSettings producerSettings;
	private Set<Map.Entry<String, String>> customHeadersEntrySet;
	private ConcurrentHashMap<String, Producer<byte[]>> producerCache = new ConcurrentHashMap<>();

	@Override
	@SneakyThrows
	public void doInitialize() {

		ValidationUtils.requireNonNull(config, "config is required");

		topic = config.getTopic();
		client = config.getClientBuilder().build();
		isTopicTemplated = config.isTopicTemplated();
		customHeadersEntrySet = config.getCustomHeadersEntrySet();
		producerSettings = new PulsarUtils.ProducerSettings(
			config.isHasProducerName() ? config.getProducerName() : null,
			config.getCompressionType(), config.isBatchingEnabled(), config.getBatchingMaxPublishDelay(), config.getBatchingMaxPublishDelayUnit(),
			config.isHasBatchingMaxMessages() ? config.getBatchingMaxMessages() : null,
			config.isBlockIfQueueFull(), config.getMaxPendingMessages(),
			config.isHasSendTimeout() ? config.getSendTimeoutSeconds() : null);

		if (!isTopicTemplated) {
			defaultProducer = PulsarUtils.createProducer(client, topic, producerSettings);
		}

		// verify connection

		PulsarUtils.verifyConnection(client, topic, isTopicTemplated, config.getOperationTimeoutSeconds());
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

		var actualTopic = isTopicTemplated ? TemplateUtils.substitute(topic, message) : topic;
		var producer = isTopicTemplated ? producerCache.computeIfAbsent(actualTopic, name -> PulsarUtils.createProducer(client, name, producerSettings)) : defaultProducer;

		PulsarUtils.createMessage(producer, message, customHeadersEntrySet).send();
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
