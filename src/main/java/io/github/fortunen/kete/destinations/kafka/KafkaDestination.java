package io.github.fortunen.kete.destinations.kafka;

import java.util.Map;
import java.util.Set;

import org.apache.kafka.clients.producer.KafkaProducer;

import io.github.fortunen.kete.Component;
import io.github.fortunen.kete.Destination;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.KafkaUtils;
import io.github.fortunen.kete.utils.TemplateUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.SneakyThrows;

@Data
@Component(name = "kafka")
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
public class KafkaDestination extends Destination<KafkaDestinationConfig> {

	public static final int CLUSTER_DESCRIBE_TIMEOUT_SECONDS = 10;

	private String topic;
	private boolean isTopicTemplated;
	private KafkaProducer<String, byte[]> producer;
	private Set<Map.Entry<String, byte[]>> customHeadersBytesEntrySet;

	@Override
	@SneakyThrows
	public void doInitialize() {

		ValidationUtils.requireNonNull(config, "config is required");

		topic = config.getTopic();
		isTopicTemplated = config.isTopicTemplated();
		customHeadersBytesEntrySet = config.getCustomHeadersBytesEntrySet();

		// verify connection, before there is a producer to close: closing either client without a limit
		// waits for the answer that already timed out

		KafkaUtils.verifyConnection(config.getProducerConfiguration(), CLUSTER_DESCRIBE_TIMEOUT_SECONDS);

		producer = KafkaUtils.createProducer(config.getProducerConfiguration());
	}

	@Override
	public boolean isHealthy() {
		return true; // kafka-clients has no non-blocking health API (partitionsFor/flush block; metrics' connection-count legitimately reads 0 on idle-reaped connections); the producer self-heals and failures surface on send
	}

	@Override
	@SneakyThrows
	public void doSend(EventMessage message) {

		ValidationUtils.requireNonNull(message, "message is required");

		var actualTopic = isTopicTemplated ? TemplateUtils.substitute(topic, message) : topic;

		KafkaUtils.send(producer, KafkaUtils.createRecord(actualTopic, message, customHeadersBytesEntrySet));
	}

	@Override
	public void doClose() {
		ValidationUtils.tryClose(producer, "producer");
	}
}
