package io.github.fortunen.kete.unittests.utils.kafkautils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.KafkaUtils;

public class createProducerConfigurationTests {

	@Test
	public void shouldHandOverEverySettingToKafkaAsItWasWritten() {

		// arrange

		var settings = new HashMap<String, Object>();
		settings.put("bootstrap.servers", "a.example:9092,b.example:9092");
		settings.put("sasl.jaas.config", "org.example.LoginModule required username=\"a\\b\" password=\"$1 'x' é日本\";");
		settings.put("client.id", "${eventType}-${env:PATH}-${sys:user.home}");
		settings.put("ssl.endpoint.identification.algorithm", "");
		settings.put("ssl.truststore.certificates", "line 1\nline 2\r\nline 3");
		settings.put("linger.ms", 7);
		settings.put("unknown.to.kafka", "kept");

		// act

		var producerConfiguration = KafkaUtils.createProducerConfiguration(new MapConfiguration(settings));

		// assert

		assertThat(producerConfiguration).isEqualTo(settings);
	}

	@Test
	public void shouldLeaveOutSettingsWithoutValue() {

		// arrange

		var settings = new HashMap<String, Object>();
		settings.put("acks", null);
		settings.put("retries", "3");

		// act

		var producerConfiguration = KafkaUtils.createProducerConfiguration(new MapConfiguration(settings));

		// assert

		assertThat(producerConfiguration).isEqualTo(Map.of("retries", "3"));
	}

	@Test
	public void shouldNotChangeTheConfigurationOfTheRouteWithTheResult() {

		// arrange

		var configuration = new MapConfiguration(new HashMap<>(Map.of("topic", "events")));

		// act

		KafkaUtils.createProducerConfiguration(configuration).remove("topic");

		// assert

		assertThat(configuration.getString("topic")).isEqualTo("events");
	}

	@Test
	public void shouldReturnNothingForAnEmptyConfiguration() {

		// act

		var producerConfiguration = KafkaUtils.createProducerConfiguration(new MapConfiguration(new HashMap<>()));

		// assert

		assertThat(producerConfiguration).isEqualTo(new Properties());
	}

	@Test
	public void shouldThrowWhenConfigurationNull() {

		// act

		var thrown = catchThrowable(() -> KafkaUtils.createProducerConfiguration(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("configuration is required");
	}
}
