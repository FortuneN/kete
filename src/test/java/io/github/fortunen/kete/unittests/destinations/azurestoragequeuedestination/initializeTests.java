package io.github.fortunen.kete.unittests.destinations.azurestoragequeuedestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.time.Duration;

import javax.net.ssl.SSLContext;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.azure.storage.queue.QueueClient;
import com.azure.storage.queue.QueueClientBuilder;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.destinations.azurestoragequeue.AzureStorageQueueDestination;
import io.github.fortunen.kete.destinations.azurestoragequeue.AzureStorageQueueDestinationConfig;

public class initializeTests {

	private TlsMaterial tls;
	private QueueClientBuilder queueClientBuilder;
	private HttpClient probeClient;
	private AzureStorageQueueDestination destination;
	private AzureStorageQueueDestinationConfig config;
	private HttpClient.Builder probeClientBuilder;

	@BeforeEach
	void setUp() {

		tls = mock(TlsMaterial.class);
		probeClient = mock(HttpClient.class);
		config = mock(AzureStorageQueueDestinationConfig.class);
		probeClientBuilder = mock(HttpClient.Builder.class, RETURNS_SELF);

		when(config.getTls()).thenReturn(tls);
		when(config.getTimeout()).thenReturn(Duration.ofSeconds(7));
		when(probeClientBuilder.build()).thenReturn(probeClient);

		queueClientBuilder = mock(QueueClientBuilder.class, RETURNS_SELF);

		when(config.getQueue()).thenReturn("keycloak-events");
		when(config.getQueueClientBuilder()).thenReturn(queueClientBuilder);
		when(config.getQueueServiceEndpoint()).thenReturn("https://service.example");

		destination = new AzureStorageQueueDestination();
		destination.setConfig(config);
	}

	private void initialize() {
		try (var httpClients = mockStatic(HttpClient.class)) {
			httpClients.when(HttpClient::newBuilder).thenReturn(probeClientBuilder);
			destination.doInitialize();
		}
	}

	@Test
	public void shouldProbeServiceEndpoint() throws Exception {

		// arrange

		var request = ArgumentCaptor.forClass(HttpRequest.class);

		// act

		initialize();

		// assert

		verify(probeClient).send(request.capture(), any());
		assertThat(request.getValue().uri()).isEqualTo(URI.create("https://service.example"));
		assertThat(request.getValue().timeout()).contains(Duration.ofSeconds(7));
		verify(probeClientBuilder, never()).sslContext(any());
	}

	@Test
	public void shouldProbeWithConfiguredTls() {

		// arrange

		var sslContext = mock(SSLContext.class);
		when(tls.isEnabled()).thenReturn(true);
		when(tls.getKeyStoreAndTrustStoreSSLContext()).thenReturn(sslContext);

		// act

		initialize();

		// assert

		verify(probeClientBuilder).sslContext(sslContext);
	}

	@Test
	public void shouldFailWhenServiceIsUnreachable() throws Exception {

		// arrange

		when(probeClient.send(any(), any())).thenThrow(new ConnectException("Connection refused"));

		// act

		var thrown = catchThrowable(() -> initialize());

		// assert

		assertThat(thrown).isInstanceOf(ConnectException.class).hasMessage("Connection refused");
	}

	@Test
	public void shouldCreateClientForFixedQueue() {

		// arrange

		var queueClient = mock(QueueClient.class);
		when(queueClientBuilder.buildClient()).thenReturn(queueClient);

		// act

		initialize();

		// assert

		verify(queueClientBuilder).queueName("keycloak-events");
		assertThat(destination.getQueueClient()).isSameAs(queueClient);
	}

	@Test
	public void shouldNotCreateClientForTemplatedQueue() {

		// arrange

		when(config.isQueueTemplated()).thenReturn(true);
		when(config.getQueue()).thenReturn("events-${realmLowerCase}");

		// act

		initialize();

		// assert

		verify(queueClientBuilder, never()).buildClient();
	}
}
