package io.github.fortunen.kete.unittests.destinations.azureservicebusdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.net.ConnectException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.time.Duration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.azure.messaging.servicebus.ServiceBusClientBuilder;
import com.azure.messaging.servicebus.ServiceBusClientBuilder.ServiceBusSenderClientBuilder;
import com.azure.messaging.servicebus.ServiceBusSenderClient;

import io.github.fortunen.kete.destinations.azureservicebus.AzureServiceBusDestination;
import io.github.fortunen.kete.destinations.azureservicebus.AzureServiceBusDestinationConfig;

public class initializeTests {

	private ServiceBusSenderClient senderClient;
	private AzureServiceBusDestination destination;
	private AzureServiceBusDestinationConfig config;
	private ServiceBusSenderClientBuilder senderBuilder;

	@BeforeEach
	void setUp() {

		senderClient = mock(ServiceBusSenderClient.class);
		config = mock(AzureServiceBusDestinationConfig.class);
		senderBuilder = mock(ServiceBusSenderClientBuilder.class, RETURNS_SELF);

		var serviceBusClientBuilder = mock(ServiceBusClientBuilder.class);

		when(senderBuilder.buildClient()).thenReturn(senderClient);
		when(serviceBusClientBuilder.sender()).thenReturn(senderBuilder);

		when(config.getServiceEndpointPort()).thenReturn(5671);
		when(config.getServiceEndpointHost()).thenReturn("127.0.0.1");
		when(config.getTimeout()).thenReturn(Duration.ofSeconds(7));
		when(config.getServiceBusClientBuilder()).thenReturn(serviceBusClientBuilder);

		destination = new AzureServiceBusDestination();
		destination.setConfig(config);
	}

	private void useQueue(String queue, boolean isTemplated) {
		when(config.isHasQueue()).thenReturn(true);
		when(config.getQueue()).thenReturn(queue);
		when(config.isQueueTemplated()).thenReturn(isTemplated);
	}

	private void useTopic(String topic, boolean isTemplated) {
		when(config.isHasTopic()).thenReturn(true);
		when(config.getTopic()).thenReturn(topic);
		when(config.isTopicTemplated()).thenReturn(isTemplated);
	}

	private void initialize() {
		try (var sockets = mockConstruction(Socket.class)) {
			destination.doInitialize();
		}
	}

	@Test
	public void shouldCreateSenderForFixedQueue() {

		// arrange

		useQueue("keycloak-events", false);

		// act

		initialize();

		// assert

		verify(senderBuilder).queueName("keycloak-events");
		verify(senderBuilder, never()).topicName(any());
		assertThat(destination.getSenderClient()).isSameAs(senderClient);
	}

	@Test
	public void shouldCreateSenderForFixedTopic() {

		// arrange

		useTopic("keycloak-events", false);

		// act

		initialize();

		// assert

		verify(senderBuilder).topicName("keycloak-events");
		verify(senderBuilder, never()).queueName(any());
		assertThat(destination.getSenderClient()).isSameAs(senderClient);
	}

	@Test
	public void shouldNotCreateSenderForTemplatedQueue() {

		// arrange

		useQueue("events-${realmLowerCase}", true);

		// act

		initialize();

		// assert

		verify(senderBuilder, never()).buildClient();
	}

	@Test
	public void shouldNotCreateSenderForTemplatedTopic() {

		// arrange

		useTopic("events-${realmLowerCase}", true);

		// act

		initialize();

		// assert

		verify(senderBuilder, never()).buildClient();
	}

	@Test
	public void shouldVerifyServiceEndpointWithinTimeout() throws Exception {

		try (var sockets = mockConstruction(Socket.class)) {

			// arrange

			useQueue("keycloak-events", false);

			// act

			destination.doInitialize();

			// assert

			var socket = sockets.constructed().get(0);
			verify(socket).connect(new InetSocketAddress("127.0.0.1", 5671), 7000);
			verify(socket).close();
		}
	}

	@Test
	public void shouldFailWhenServiceEndpointIsUnreachable() {

		try (var sockets = mockConstruction(Socket.class, (socket, settings) -> doThrow(new ConnectException("Connection refused")).when(socket).connect(any(), anyInt()))) {

			// arrange

			useQueue("keycloak-events", false);

			// act

			var thrown = catchThrowable(() -> destination.doInitialize());

			// assert

			assertThat(thrown).isInstanceOf(ConnectException.class).hasMessage("Connection refused");
		}
	}
}
