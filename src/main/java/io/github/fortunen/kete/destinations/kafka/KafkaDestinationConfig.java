package io.github.fortunen.kete.destinations.kafka;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

import org.apache.kafka.clients.producer.ProducerConfig;

import io.github.fortunen.kete.DestinationConfig;
import io.github.fortunen.kete.utils.KafkaUtils;
import io.github.fortunen.kete.utils.TemplateUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.SneakyThrows;

@Data
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true, exclude = {"producerConfiguration"})
public class KafkaDestinationConfig extends DestinationConfig {

	public static final String TOPIC = "topic";

	private String topic;
	private boolean transactional;
	private boolean isTopicTemplated;
	private Properties producerConfiguration;
	private Set<Map.Entry<String, byte[]>> customHeadersBytesEntrySet;
	private Map<String, byte[]> customHeadersBytes = new LinkedHashMap<>();

	@Override
	@SneakyThrows
	protected void doInitialize() {

		ValidationUtils.requireNonNull(configuration, "configuration is required");

		// producerConfiguration

		producerConfiguration = KafkaUtils.createProducerConfiguration(configuration);

		// bootstrapServers

		ValidationUtils.requireNonBlank(producerConfiguration.getProperty(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG), ProducerConfig.BOOTSTRAP_SERVERS_CONFIG + " is required");

		// topic

		topic = ValidationUtils.requireNonBlank(producerConfiguration.getProperty(TOPIC), TOPIC + " is required").trim();

		producerConfiguration.remove(TOPIC);

		// login modules, defaults and tls

		KafkaUtils.useShadedLoginModules(producerConfiguration);
		KafkaUtils.applyDefaults(producerConfiguration);
		KafkaUtils.applyTls(producerConfiguration, tls);

		// transactional

		transactional = producerConfiguration.containsKey(ProducerConfig.TRANSACTIONAL_ID_CONFIG);

		ValidationUtils.requireFalse(transactional, "transactional producers are not supported with connection pooling");

		// precomputed fields

		isTopicTemplated = TemplateUtils.containsTemplate(topic);
		customHeadersBytes = KafkaUtils.createHeaderBytes(getCustomHeaders());
		customHeadersBytesEntrySet = customHeadersBytes.entrySet();
	}
}
