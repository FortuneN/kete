package io.github.fortunen.kete.unittests.utils.azureservicebusutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

import com.azure.messaging.servicebus.ServiceBusClientBuilder;
import com.azure.messaging.servicebus.ServiceBusClientBuilder.ServiceBusSenderClientBuilder;
import com.azure.messaging.servicebus.ServiceBusSenderClient;

import io.github.fortunen.kete.utils.AzureServiceBusUtils;

public class createSenderTests {

	private static final String CONNECTION_STRING = "Endpoint=sb://events.servicebus.windows.net/;SharedAccessKeyName=send;SharedAccessKey=c2VjcmV0";

	private final ServiceBusSenderClient client = mock(ServiceBusSenderClient.class);
	private final ServiceBusClientBuilder clientBuilder = mock(ServiceBusClientBuilder.class);
	private final ServiceBusSenderClientBuilder senderBuilder = mock(ServiceBusSenderClientBuilder.class, RETURNS_SELF);

	private void useMocks() {
		when(clientBuilder.sender()).thenReturn(senderBuilder);
		when(senderBuilder.buildClient()).thenReturn(client);
	}

	@Test
	public void shouldCreateASenderForAQueue() {

		// arrange

		useMocks();

		// act

		var result = AzureServiceBusUtils.createSender(clientBuilder, "keycloak", true);

		// assert

		assertThat(result).isSameAs(client);
		verify(senderBuilder).queueName("keycloak");
		verify(senderBuilder, never()).topicName(any());
	}

	@Test
	public void shouldCreateASenderForATopic() {

		// arrange

		useMocks();

		// act

		var result = AzureServiceBusUtils.createSender(clientBuilder, "keycloak", false);

		// assert

		assertThat(result).isSameAs(client);
		verify(senderBuilder).topicName("keycloak");
		verify(senderBuilder, never()).queueName(any());
	}

	@Test
	public void shouldCreateSeveralSendersWithOneBuilder() {

		// arrange

		var sharedBuilder = new ServiceBusClientBuilder().connectionString(CONNECTION_STRING);

		// act

		try (var queueSender = AzureServiceBusUtils.createSender(sharedBuilder, "queue-1", true); var topicSender = AzureServiceBusUtils.createSender(sharedBuilder, "topic-1", false)) {

			// assert

			assertThat(queueSender.getEntityPath()).isEqualTo("queue-1");
			assertThat(topicSender.getEntityPath()).isEqualTo("topic-1");
			assertThat(queueSender.getFullyQualifiedNamespace()).isEqualTo("events.servicebus.windows.net");
			assertThat(topicSender.getFullyQualifiedNamespace()).isEqualTo("events.servicebus.windows.net");
		}
	}

	@Test
	public void shouldThrowWhenTheNameIsNullOrEmpty() {

		for (var name : new String[] { null, "" }) {

			// arrange

			var sharedBuilder = new ServiceBusClientBuilder().connectionString(CONNECTION_STRING);

			// act

			var ofQueue = catchThrowable(() -> AzureServiceBusUtils.createSender(sharedBuilder, name, true));
			var ofTopic = catchThrowable(() -> AzureServiceBusUtils.createSender(sharedBuilder, name, false));

			// assert

			assertThat(ofQueue).isExactlyInstanceOf(IllegalStateException.class);
			assertThat(ofTopic).isExactlyInstanceOf(IllegalStateException.class);
		}
	}

	@Test
	public void shouldThrowWhenTheClientBuilderIsNull() {

		// act

		var thrown = catchThrowable(() -> AzureServiceBusUtils.createSender(null, "keycloak", true));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("clientBuilder is required");
	}
}
