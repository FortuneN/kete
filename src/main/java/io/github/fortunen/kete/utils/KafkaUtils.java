package io.github.fortunen.kete.utils;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import org.apache.commons.configuration2.MapConfiguration;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.ByteArraySerializer;
import org.apache.kafka.common.serialization.StringSerializer;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.TlsMaterial;
import lombok.SneakyThrows;

public final class KafkaUtils {

	private KafkaUtils() {}

	public static final int DEFAULT_LINGER_MS = 5;
	public static final int DEFAULT_BATCH_SIZE = 32768;
	public static final int DEFAULT_RETRIES = Integer.MAX_VALUE;
	public static final int MAX_IDEMPOTENT_REQUESTS_IN_FLIGHT = 5;
	public static final int ADMIN_CLOSE_TIMEOUT_SECONDS = 1;
	public static final String DEFAULT_COMPRESSION_TYPE = "lz4";
	public static final String SASL_JAAS_CONFIG = "sasl.jaas.config";

	// Constructed at runtime to prevent Maven Shade Plugin from rewriting the value.
	// The shade plugin rewrites "org.apache.kafka." string constants to "kete.org.apache.kafka.",
	// which would make both constants identical and the config-rewrite comparison a no-op.

	private static final String KAFKA_PACKAGE_PREFIX = String.join(".", "org", "apache", "kafka") + ".";
	private static final String SHADED_KAFKA_PACKAGE_PREFIX = "kete.org.apache.kafka.";

	public static Properties createProducerConfiguration(MapConfiguration configuration) {

		ValidationUtils.requireNonNull(configuration, "configuration is required");

		var producerConfiguration = new Properties();

		configuration.getKeys().forEachRemaining(key -> {

			var value = configuration.getProperty(key);

			if (ValidationUtils.isNotNull(value)) {
				producerConfiguration.put(key, value);
			}
		});

		return producerConfiguration;
	}

	// rewrites unshaded Kafka class names to shaded equivalents

	public static void useShadedLoginModules(Properties producerConfiguration) {

		ValidationUtils.requireNonNull(producerConfiguration, "producerConfiguration is required");

		var jaasConfig = producerConfiguration.getProperty(SASL_JAAS_CONFIG);

		if (ValidationUtils.isNotBlank(jaasConfig) && jaasConfig.contains(KAFKA_PACKAGE_PREFIX) && !jaasConfig.contains(SHADED_KAFKA_PACKAGE_PREFIX)) {
			producerConfiguration.put(SASL_JAAS_CONFIG, jaasConfig.replace(KAFKA_PACKAGE_PREFIX, SHADED_KAFKA_PACKAGE_PREFIX));
		}
	}

	public static void applyDefaults(Properties producerConfiguration) {

		ValidationUtils.requireNonNull(producerConfiguration, "producerConfiguration is required");

		// pin the reliable delivery pair explicitly so a future kafka-clients default change
		// cannot silently weaken it; only when acks is not user-set, because an explicit
		// enable.idempotence=true combined with a user-chosen acks=1 would fail construction,
		// and so would one with settings that an idempotent producer cannot have

		if (!producerConfiguration.containsKey(ProducerConfig.ACKS_CONFIG)) {

			producerConfiguration.put(ProducerConfig.ACKS_CONFIG, "all");

			if (allowsIdempotence(producerConfiguration)) {
				producerConfiguration.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, "true");
			} else {
				producerConfiguration.putIfAbsent(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, "false");
			}
		}

		producerConfiguration.putIfAbsent(ProducerConfig.LINGER_MS_CONFIG, DEFAULT_LINGER_MS);
		producerConfiguration.putIfAbsent(ProducerConfig.BATCH_SIZE_CONFIG, DEFAULT_BATCH_SIZE);
		producerConfiguration.putIfAbsent(ProducerConfig.COMPRESSION_TYPE_CONFIG, DEFAULT_COMPRESSION_TYPE);
		producerConfiguration.putIfAbsent(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
		producerConfiguration.putIfAbsent(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, ByteArraySerializer.class.getName());
	}

	public static void applyTls(Properties producerConfiguration, TlsMaterial tls) {

		ValidationUtils.requireNonNull(producerConfiguration, "producerConfiguration is required");
		ValidationUtils.requireNonNull(tls, "tls is required");

		if (!tls.isEnabled()) {
			return;
		}

		if (tls.isVerifyHostname()) {
			producerConfiguration.put("ssl.endpoint.identification.algorithm", "https");
		}

		var securityProtocol = ValidationUtils.requireNonBlank(producerConfiguration.getProperty("security.protocol"), ".destination.security.protocol is required").trim();

		ValidationUtils.requireTrue(securityProtocol.equals("SSL") || securityProtocol.equals("SASL_SSL"), ".destination.security.protocol must be 'SSL' or 'SASL_SSL' when TLS is enabled");

		putIfNotBlank(producerConfiguration, "ssl.protocol", tls.getVersion());

		// trust store

		putIfNotBlank(producerConfiguration, "ssl.truststore.type", tls.getTrustStoreType());
		producerConfiguration.put("ssl.truststore.location", tls.getTrustStoreFilePath());
		putIfNotBlank(producerConfiguration, "ssl.truststore.password", tls.getTrustStorePassword());
		putIfNotBlank(producerConfiguration, "ssl.trustmanager.algorithm", tls.getTrustManagerAlgorithm());

		// key store (only for mTLS)

		if (tls.isKeyStoreConfigured()) {
			putIfNotBlank(producerConfiguration, "ssl.keystore.type", tls.getKeyStoreType());
			producerConfiguration.put("ssl.keystore.location", tls.getKeyStoreFilePath());
			putIfNotBlank(producerConfiguration, "ssl.keystore.password", tls.getKeyStorePassword());
			putIfNotBlank(producerConfiguration, "ssl.key.password", tls.getKeyPassword());
			putIfNotBlank(producerConfiguration, "ssl.keymanager.algorithm", tls.getKeyManagerAlgorithm());
		}
	}

	public static Map<String, byte[]> createHeaderBytes(Map<String, String> customHeaders) {

		ValidationUtils.requireNonNull(customHeaders, "customHeaders is required");

		var headerBytes = new LinkedHashMap<String, byte[]>();

		customHeaders.forEach((key, value) -> headerBytes.put(key, value.getBytes(StandardCharsets.UTF_8)));

		return headerBytes;
	}

	// closing the client without a limit would wait for the answer that already timed out

	public static void verifyConnection(Properties producerConfiguration, int timeoutSeconds) {
		withExtensionClassLoader(() -> {
			describeCluster(producerConfiguration, timeoutSeconds);
			return null;
		});
	}

	public static KafkaProducer<String, byte[]> createProducer(Properties producerConfiguration) {
		return withExtensionClassLoader(() -> new KafkaProducer<>(producerConfiguration));
	}

	public static ProducerRecord<String, byte[]> createRecord(String topic, EventMessage message, Set<Map.Entry<String, byte[]>> customHeaders) {

		ValidationUtils.requireNonNull(message, "message is required");
		ValidationUtils.requireNonNull(customHeaders, "customHeaders is required");

		var producerRecord = new ProducerRecord<String, byte[]>(topic, message.eventType(), message.eventBody());
		var headers = producerRecord.headers();

		for (var entry : customHeaders) {
			headers.add(entry.getKey(), entry.getValue());
		}

		headers.add(Constants.MESSAGE_HEADER_EVENT_KIND, message.kindBytes());
		headers.add(Constants.MESSAGE_HEADER_EVENT_TYPE, message.eventTypeBytes());
		headers.add(Constants.MESSAGE_HEADER_CONTENT_TYPE, message.contentTypeBytes());

		return producerRecord;
	}

	// blocks until the broker acknowledges the record and throws when it does not

	@SneakyThrows
	public static void send(KafkaProducer<String, byte[]> producer, ProducerRecord<String, byte[]> producerRecord) {

		ValidationUtils.requireNonNull(producer, "producer is required");

		producer.send(producerRecord).get();
	}

	@SneakyThrows
	private static void describeCluster(Properties producerConfiguration, int timeoutSeconds) {

		var admin = AdminClient.create(producerConfiguration);

		try {
			admin.describeCluster().clusterId().get(Duration.ofSeconds(timeoutSeconds).toMillis(), TimeUnit.MILLISECONDS);
		} finally {
			admin.close(Duration.ofSeconds(ADMIN_CLOSE_TIMEOUT_SECONDS));
		}
	}

	// JAAS LoginContext uses Thread Context ClassLoader to find LoginModule classes.
	// After shading, classes like PlainLoginModule live under kete.org.apache.kafka.*
	// but are only visible to the classloader that loaded this JAR (Keycloak's provider classloader).
	// We temporarily set the TCCL so JAAS can discover shaded LoginModule classes.

	private static <T> T withExtensionClassLoader(Supplier<T> action) {

		var originalClassLoader = Thread.currentThread().getContextClassLoader();

		try {
			Thread.currentThread().setContextClassLoader(KafkaUtils.class.getClassLoader());
			return action.get();
		} finally {
			Thread.currentThread().setContextClassLoader(originalClassLoader);
		}
	}

	private static boolean allowsIdempotence(Properties producerConfiguration) {

		var retries = ValidationUtils.tryParseInt(producerConfiguration.getProperty(ProducerConfig.RETRIES_CONFIG));
		var requestsInFlight = ValidationUtils.tryParseInt(producerConfiguration.getProperty(ProducerConfig.MAX_IN_FLIGHT_REQUESTS_PER_CONNECTION));

		return retries.orElse(DEFAULT_RETRIES) != 0 && requestsInFlight.orElse(MAX_IDEMPOTENT_REQUESTS_IN_FLIGHT) <= MAX_IDEMPOTENT_REQUESTS_IN_FLIGHT;
	}

	private static void putIfNotBlank(Properties properties, String key, String value) {
		if (ValidationUtils.isNotBlank(value)) {
			properties.put(key, value);
		}
	}
}
