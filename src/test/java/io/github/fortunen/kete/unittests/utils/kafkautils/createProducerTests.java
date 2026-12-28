package io.github.fortunen.kete.unittests.utils.kafkautils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mockConstruction;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Properties;

import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.common.config.ConfigException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.testutils.SilentServer;
import io.github.fortunen.kete.utils.KafkaUtils;

public class createProducerTests {

	private ClassLoader originalClassLoader;
	private ClassLoader classLoaderOfKeycloak;

	// the threads of Keycloak cannot see the classes inside the jar of the extension

	@BeforeEach
	void setUp() {
		originalClassLoader = Thread.currentThread().getContextClassLoader();
		classLoaderOfKeycloak = ClassLoader.getPlatformClassLoader();
		Thread.currentThread().setContextClassLoader(classLoaderOfKeycloak);
	}

	@AfterEach
	void tearDown() {
		Thread.currentThread().setContextClassLoader(originalClassLoader);
	}

	@Test
	public void shouldFindTheClassesOfKafkaFromAThreadOfKeycloak() throws Exception {

		// arrange - closing a producer waits for its running request, so that one must not take long

		try (var server = new SilentServer()) {

			var producerConfiguration = new Properties();
			producerConfiguration.put("client.id", "keycloak-events");
			producerConfiguration.put("request.timeout.ms", "100");
			producerConfiguration.put("delivery.timeout.ms", "1000");
			producerConfiguration.put("bootstrap.servers", server.getHost() + ":" + server.getPort());
			producerConfiguration.put("security.protocol", "SASL_PLAINTEXT");
			producerConfiguration.put("sasl.mechanism", "PLAIN");
			producerConfiguration.put("sasl.jaas.config", "org.apache.kafka.common.security.plain.PlainLoginModule required username=\"user\" password=\"secret\";");
			KafkaUtils.applyDefaults(producerConfiguration);

			// act

			var producer = KafkaUtils.createProducer(producerConfiguration);

			// assert

			assertThat(producer.metrics().keySet()).extracting(metric -> metric.tags().get("client-id")).contains("keycloak-events");
			assertThat(Thread.currentThread().getContextClassLoader()).isSameAs(classLoaderOfKeycloak);

			// cleanup

			producer.close(Duration.ZERO);
		}
	}

	@Test
	public void shouldCreateTheProducerWithTheClassLoaderOfTheExtension() {

		// arrange

		var arguments = new ArrayList<Object>();
		var classLoaders = new ArrayList<ClassLoader>();
		var producerConfiguration = new Properties();

		try (var producers = mockConstruction(KafkaProducer.class, (producer, context) -> {
			arguments.addAll(context.arguments());
			classLoaders.add(Thread.currentThread().getContextClassLoader());
		})) {

			// act

			var producer = KafkaUtils.createProducer(producerConfiguration);

			// assert

			assertThat(producers.constructed()).containsExactly(producer);
			assertThat(arguments).containsExactly(producerConfiguration);
			assertThat(classLoaders).containsExactly(KafkaUtils.class.getClassLoader());
		}
	}

	@Test
	public void shouldPassOnWhyKafkaRefusesTheConfiguration() {

		// arrange

		var producerConfiguration = new Properties();
		producerConfiguration.put("bootstrap.servers", "127.0.0.1:9092");
		producerConfiguration.put("compression.type", "rar");
		KafkaUtils.applyDefaults(producerConfiguration);

		// act

		var thrown = catchThrowable(() -> KafkaUtils.createProducer(producerConfiguration));

		// assert

		assertThat(thrown).isInstanceOf(ConfigException.class).hasMessageContaining("compression.type");
		assertThat(Thread.currentThread().getContextClassLoader()).isSameAs(classLoaderOfKeycloak);
	}
}
