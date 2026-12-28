package io.github.fortunen.kete.unittests.utils.kafkautils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.awaitility.Awaitility.await;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Properties;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.DescribeClusterResult;
import org.apache.kafka.common.KafkaFuture;
import org.apache.kafka.common.config.ConfigException;
import org.apache.kafka.common.errors.ClusterAuthorizationException;
import org.apache.kafka.common.protocol.ApiKeys;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.testutils.FakeKafka;
import io.github.fortunen.kete.testutils.SilentServer;
import io.github.fortunen.kete.utils.KafkaUtils;

public class verifyConnectionTests {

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

	private static Properties withBootstrapServers(String bootstrapServers) {

		var producerConfiguration = new Properties();
		producerConfiguration.put("bootstrap.servers", bootstrapServers);

		return producerConfiguration;
	}

	@Test
	public void shouldAcceptAClusterThatAnswersAndHangUp() throws Exception {

		// arrange

		try (var kafka = new FakeKafka()) {

			var producerConfiguration = withBootstrapServers(kafka.getBootstrapServers());

			// act

			var thrown = catchThrowable(() -> KafkaUtils.verifyConnection(producerConfiguration, 10));

			// assert

			assertThat(thrown).isNull();
			assertThat(kafka.getAnsweredRequests()).contains(ApiKeys.DESCRIBE_CLUSTER);
			assertThat(Thread.currentThread().getContextClassLoader()).isSameAs(classLoaderOfKeycloak);
			await().atMost(Duration.ofSeconds(5)).until(() -> kafka.getOpenConnections() == 0);
		}
	}

	// the login module is only found with the class loader of the extension: without it, there would be no client that can time out

	@Test
	public void shouldGiveUpOnAServerThatNeverAnswers() throws Exception {

		// arrange

		try (var server = new SilentServer()) {

			var producerConfiguration = withBootstrapServers(server.getHost() + ":" + server.getPort());
			producerConfiguration.put("security.protocol", "SASL_PLAINTEXT");
			producerConfiguration.put("sasl.mechanism", "PLAIN");
			producerConfiguration.put("sasl.jaas.config", "org.apache.kafka.common.security.plain.PlainLoginModule required username=\"user\" password=\"secret\";");
			var start = System.nanoTime();

			// act

			var thrown = catchThrowable(() -> KafkaUtils.verifyConnection(producerConfiguration, 1));

			// assert

			assertThat(thrown).isInstanceOf(TimeoutException.class);
			assertThat(Duration.ofNanos(System.nanoTime() - start)).isBetween(Duration.ofMillis(900), Duration.ofSeconds(8));
			assertThat(Thread.currentThread().getContextClassLoader()).isSameAs(classLoaderOfKeycloak);
			assertThat(server.getAcceptedConnections()).isPositive();
			await().atMost(Duration.ofSeconds(5)).until(() -> server.getOpenConnections() == 0);
		}
	}

	@Test
	@SuppressWarnings("unchecked")
	public void shouldWaitForTheAnswerAsLongAsAskedAndThenCloseWithinASecond() throws Exception {

		// arrange

		var admin = mock(AdminClient.class);
		var description = mock(DescribeClusterResult.class);
		var clusterId = mock(KafkaFuture.class);
		var failure = new ExecutionException(new ClusterAuthorizationException("not allowed"));
		var producerConfiguration = withBootstrapServers("a.example:9092");
		var classLoaders = new ArrayList<ClassLoader>();
		when(admin.describeCluster()).thenReturn(description);
		when(description.clusterId()).thenReturn(clusterId);
		when(clusterId.get(7_000, TimeUnit.MILLISECONDS)).thenThrow(failure);

		try (var adminClients = mockStatic(AdminClient.class)) {

			adminClients.when(() -> AdminClient.create(producerConfiguration)).thenAnswer(invocation -> {
				classLoaders.add(Thread.currentThread().getContextClassLoader());
				return admin;
			});

			// act

			var thrown = catchThrowable(() -> KafkaUtils.verifyConnection(producerConfiguration, 7));

			// assert

			var inOrder = inOrder(clusterId, admin);
			inOrder.verify(clusterId).get(7_000, TimeUnit.MILLISECONDS);
			inOrder.verify(admin).close(Duration.ofSeconds(1));
			inOrder.verifyNoMoreInteractions();
			assertThat(thrown).isSameAs(failure);
			assertThat(classLoaders).containsExactly(KafkaUtils.class.getClassLoader());
		}
	}

	@Test
	public void shouldPassOnWhyKafkaRefusesTheConfiguration() {

		// act

		var thrown = catchThrowable(() -> KafkaUtils.verifyConnection(withBootstrapServers("not-a-server"), 1));

		// assert

		assertThat(thrown).hasRootCauseInstanceOf(ConfigException.class).rootCause().hasMessageContaining("not-a-server");
		assertThat(Thread.currentThread().getContextClassLoader()).isSameAs(classLoaderOfKeycloak);
	}
}
