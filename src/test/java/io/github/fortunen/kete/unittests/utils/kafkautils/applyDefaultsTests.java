package io.github.fortunen.kete.unittests.utils.kafkautils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.config.ConfigException;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.KafkaUtils;

public class applyDefaultsTests {

	private static final Map<String, Object> DEFAULTS = Map.of(
		"acks", "all",
		"enable.idempotence", "true",
		"linger.ms", 5,
		"batch.size", 32768,
		"compression.type", "lz4",
		"key.serializer", "org.apache.kafka.common.serialization.StringSerializer",
		"value.serializer", "org.apache.kafka.common.serialization.ByteArraySerializer"
	);

	private static Map<String, Object> defaultsWith(String key, Object value) {

		var expected = new HashMap<>(DEFAULTS);
		expected.put(key, value);

		return expected;
	}

	@Test
	public void shouldSetTheDocumentedDefaults() {

		// arrange

		var producerConfiguration = new Properties();

		// act

		KafkaUtils.applyDefaults(producerConfiguration);

		// assert

		assertThat(producerConfiguration).isEqualTo(DEFAULTS);
	}

	@Test
	public void shouldSetDefaultsThatKafkaAccepts() {

		// arrange

		var producerConfiguration = new Properties();
		producerConfiguration.put("bootstrap.servers", "127.0.0.1:9092");

		// act

		KafkaUtils.applyDefaults(producerConfiguration);

		// assert

		var accepted = new ProducerConfig(producerConfiguration);
		assertThat(accepted.getString("acks")).isEqualTo("-1");
		assertThat(accepted.getBoolean("enable.idempotence")).isTrue();
		assertThat(accepted.getLong("linger.ms")).isEqualTo(5);
		assertThat(accepted.getInt("batch.size")).isEqualTo(32768);
		assertThat(accepted.getString("compression.type")).isEqualTo("lz4");
	}

	@Test
	public void shouldKeepWhatTheUserHasSet() {

		for (var setting : Map.<String, Object>of(
			"linger.ms", "0",
			"batch.size", "0",
			"compression.type", "none",
			"key.serializer", "com.example.KeySerializer",
			"value.serializer", "com.example.ValueSerializer",
			"retries", "3"
		).entrySet()) {

			// arrange

			var producerConfiguration = new Properties();
			producerConfiguration.put(setting.getKey(), setting.getValue());

			// act

			KafkaUtils.applyDefaults(producerConfiguration);

			// assert

			assertThat(producerConfiguration).isEqualTo(defaultsWith(setting.getKey(), setting.getValue()));
		}
	}

	// idempotence needs acks=all: with any other value set by the user, Kafka would refuse the pair

	@Test
	public void shouldLeaveIdempotenceToKafkaWhenTheUserHasSetAcks() {

		for (var acks : new String[] { "0", "1", "all", "" }) {

			// arrange

			var producerConfiguration = new Properties();
			producerConfiguration.put("acks", acks);
			var expected = defaultsWith("acks", acks);
			expected.remove("enable.idempotence");

			// act

			KafkaUtils.applyDefaults(producerConfiguration);

			// assert

			assertThat(producerConfiguration).isEqualTo(expected);
		}
	}

	@Test
	public void shouldKeepIdempotenceOfTheUserTogetherWithAcks() {

		// arrange

		var producerConfiguration = new Properties();
		producerConfiguration.put("acks", "1");
		producerConfiguration.put("enable.idempotence", "false");
		var expected = defaultsWith("acks", "1");
		expected.put("enable.idempotence", "false");

		// act

		KafkaUtils.applyDefaults(producerConfiguration);

		// assert

		assertThat(producerConfiguration).isEqualTo(expected);
	}

	// documented: "false is honoured only when acks is also set"

	@Test
	public void shouldSwitchIdempotenceOnWhenTheUserHasNotSetAcks() {

		// arrange

		var producerConfiguration = new Properties();
		producerConfiguration.put("enable.idempotence", "false");

		// act

		KafkaUtils.applyDefaults(producerConfiguration);

		// assert

		assertThat(producerConfiguration).isEqualTo(DEFAULTS);
	}

	@Test
	public void shouldThrowWhenProducerConfigurationNull() {

		// act

		var thrown = catchThrowable(() -> KafkaUtils.applyDefaults(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("producerConfiguration is required");
	}

	// Kafka refuses an idempotent producer with either of them

	@Test
	public void shouldLeaveIdempotenceOutWhenOtherSettingsDoNotAllowIt() {

		for (var setting : List.of(Map.entry("retries", "0"), Map.entry("retries", " 0 "), Map.entry("max.in.flight.requests.per.connection", "6"), Map.entry("max.in.flight.requests.per.connection", "2147483647"))) {

			// arrange

			var producerConfiguration = new Properties();
			producerConfiguration.put("bootstrap.servers", "127.0.0.1:9092");
			producerConfiguration.put(setting.getKey(), setting.getValue());

			// act

			KafkaUtils.applyDefaults(producerConfiguration);

			// assert

			var accepted = new ProducerConfig(producerConfiguration);
			assertThat(accepted.getString("acks")).as(setting.toString()).isEqualTo("-1");
			assertThat(accepted.getBoolean("enable.idempotence")).as(setting.toString()).isFalse();
		}
	}

	@Test
	public void shouldKeepIdempotenceWithEveryValueThatAllowsIt() {

		for (var setting : List.of(Map.entry("retries", "1"), Map.entry("retries", "2147483647"), Map.entry("max.in.flight.requests.per.connection", "1"), Map.entry("max.in.flight.requests.per.connection", "5"))) {

			// arrange

			var producerConfiguration = new Properties();
			producerConfiguration.put("bootstrap.servers", "127.0.0.1:9092");
			producerConfiguration.put(setting.getKey(), setting.getValue());

			// act

			KafkaUtils.applyDefaults(producerConfiguration);

			// assert

			assertThat(new ProducerConfig(producerConfiguration).getBoolean("enable.idempotence")).as(setting.toString()).isTrue();
		}
	}

	// somebody who asks for idempotence has to hear from Kafka that the settings contradict each other

	@Test
	public void shouldNotOverruleAnExplicitWishForIdempotence() {

		// arrange

		var producerConfiguration = new Properties();
		producerConfiguration.put("bootstrap.servers", "127.0.0.1:9092");
		producerConfiguration.put("enable.idempotence", "true");
		producerConfiguration.put("retries", "0");

		// act

		KafkaUtils.applyDefaults(producerConfiguration);

		// assert

		assertThat(producerConfiguration.get("enable.idempotence")).isEqualTo("true");
		assertThat(catchThrowable(() -> new ProducerConfig(producerConfiguration))).isInstanceOf(ConfigException.class).hasMessageContaining("retries");
	}
}
