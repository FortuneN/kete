package io.github.fortunen.kete.unittests.destinations.azureeventhubsdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.azure.core.amqp.exception.AmqpException;
import com.azure.messaging.eventhubs.EventHubClientBuilder;
import com.azure.messaging.eventhubs.EventHubProducerClient;

import io.github.fortunen.kete.destinations.azureeventhubs.AzureEventHubsDestination;
import io.github.fortunen.kete.destinations.azureeventhubs.AzureEventHubsDestinationConfig;

public class initializeTests {

	private EventHubProducerClient client;
	private AzureEventHubsDestination destination;
	private AzureEventHubsDestinationConfig config;

	@BeforeEach
	void setUp() {

		client = mock(EventHubProducerClient.class);
		config = mock(AzureEventHubsDestinationConfig.class);
		var clientBuilder = mock(EventHubClientBuilder.class);

		when(clientBuilder.buildProducerClient()).thenReturn(client);
		when(config.getEventHubClientBuilder()).thenReturn(clientBuilder);

		destination = new AzureEventHubsDestination();
		destination.setConfig(config);
	}

	@Test
	public void shouldTakeOverSettingsAndCheckTheConnection() {

		// arrange

		var headers = Set.of(Map.entry("x-source", "keycloak"));
		when(config.getPartitionId()).thenReturn("1");
		when(config.getPartitionKey()).thenReturn("${realmLowerCase}");
		when(config.isHasPartitionId()).thenReturn(true);
		when(config.isHasPartitionKey()).thenReturn(true);
		when(config.isPartitionKeyTemplated()).thenReturn(true);
		when(config.getCustomHeadersEntrySet()).thenReturn(headers);

		// act

		destination.doInitialize();

		// assert

		assertThat(destination.getPartitionId()).isEqualTo("1");
		assertThat(destination.getPartitionKey()).isEqualTo("${realmLowerCase}");
		assertThat(destination.isHasPartitionId()).isTrue();
		assertThat(destination.isHasPartitionKey()).isTrue();
		assertThat(destination.isPartitionKeyTemplated()).isTrue();
		assertThat(destination.getCustomHeadersEntrySet()).isSameAs(headers);
		assertThat(destination.getProducerClient()).isSameAs(client);
		verify(client).getEventHubProperties();
	}

	@Test
	public void shouldFailWhenTheEventHubCannotBeReached() {

		// arrange

		var failure = new AmqpException(false, "connection refused", null);
		when(client.getEventHubProperties()).thenThrow(failure);

		// act

		var thrown = catchThrowable(() -> destination.doInitialize());

		// assert

		assertThat(thrown).isSameAs(failure);
	}
}
