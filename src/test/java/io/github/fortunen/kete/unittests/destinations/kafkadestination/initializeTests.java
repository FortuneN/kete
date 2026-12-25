package io.github.fortunen.kete.unittests.destinations.kafkadestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.DescribeClusterResult;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.common.KafkaFuture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.destinations.kafka.KafkaDestination;
import io.github.fortunen.kete.destinations.kafka.KafkaDestinationConfig;

@SuppressWarnings("unchecked")
public class initializeTests {

	private AdminClient admin;
	private KafkaFuture<String> clusterId;
	private KafkaDestination destination;
	private List<List<?>> producerArguments;
	private Properties producerConfiguration;
	private List<ClassLoader> clientClassLoaders;
	private ClassLoader originalClassLoader;

	@BeforeEach
	void setUp() {

		admin = mock(AdminClient.class);
		clusterId = mock(KafkaFuture.class);
		producerArguments = new ArrayList<>();
		clientClassLoaders = new ArrayList<>();
		producerConfiguration = new Properties();

		var describeCluster = mock(DescribeClusterResult.class);
		when(admin.describeCluster()).thenReturn(describeCluster);
		when(describeCluster.clusterId()).thenReturn(clusterId);

		var config = mock(KafkaDestinationConfig.class);
		when(config.getProducerConfiguration()).thenReturn(producerConfiguration);

		destination = new KafkaDestination();
		destination.setConfig(config);

		originalClassLoader = Thread.currentThread().getContextClassLoader();
		Thread.currentThread().setContextClassLoader(ClassLoader.getPlatformClassLoader());
	}

	@AfterEach
	void tearDown() {
		Thread.currentThread().setContextClassLoader(originalClassLoader);
	}

	private void initialize() {

		try (
			var adminClients = mockStatic(AdminClient.class);
			var producers = mockConstruction(KafkaProducer.class, (producer, context) -> {
				producerArguments.add(context.arguments());
				clientClassLoaders.add(Thread.currentThread().getContextClassLoader());
			})
		) {

			adminClients.when(() -> AdminClient.create(producerConfiguration)).thenAnswer(invocation -> {
				clientClassLoaders.add(Thread.currentThread().getContextClassLoader());
				return admin;
			});

			destination.doInitialize();
		}
	}

	@Test
	public void shouldCreateProducerAfterClusterAnswered() throws Exception {

		// act

		initialize();

		// assert

		verify(clusterId).get(10_000, TimeUnit.MILLISECONDS);
		verify(admin).close(Duration.ofSeconds(1));
		assertThat(destination.getProducer()).isNotNull();
		assertThat(producerArguments).containsExactly(List.of(producerConfiguration));
	}

	@Test
	public void shouldFailWithoutProducerWhenClusterDoesNotAnswer() throws Exception {

		// arrange

		when(clusterId.get(10_000, TimeUnit.MILLISECONDS)).thenThrow(new TimeoutException("no answer"));

		// act

		var thrown = catchThrowable(() -> initialize());

		// assert

		assertThat(thrown).isInstanceOf(TimeoutException.class).hasMessage("no answer");
		assertThat(producerArguments).isEmpty();
		verify(admin).close(Duration.ofSeconds(1));
	}

	@Test
	public void shouldLetClientsFindLoginModulesOfTheExtension() {

		// arrange

		var extensionClassLoader = KafkaDestination.class.getClassLoader();

		// act

		initialize();

		// assert

		assertThat(clientClassLoaders).containsExactly(extensionClassLoader, extensionClassLoader);
		assertThat(Thread.currentThread().getContextClassLoader()).isSameAs(ClassLoader.getPlatformClassLoader());
	}

	@Test
	public void shouldRestoreClassLoaderWhenClusterDoesNotAnswer() throws Exception {

		// arrange

		when(clusterId.get(10_000, TimeUnit.MILLISECONDS)).thenThrow(new TimeoutException("no answer"));

		// act

		catchThrowable(() -> initialize());

		// assert

		assertThat(Thread.currentThread().getContextClassLoader()).isSameAs(ClassLoader.getPlatformClassLoader());
	}
}
