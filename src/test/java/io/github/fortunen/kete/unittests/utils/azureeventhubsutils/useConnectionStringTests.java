package io.github.fortunen.kete.unittests.utils.azureeventhubsutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import org.junit.jupiter.api.Test;

import com.azure.messaging.eventhubs.EventHubClientBuilder;

import io.github.fortunen.kete.utils.AzureEventHubsUtils;

public class useConnectionStringTests {

	private static final String NAMESPACE = "Endpoint=sb://events.servicebus.windows.net/;SharedAccessKeyName=send;SharedAccessKey=c2VjcmV0";

	@Test
	public void shouldUseTheGivenEventHub() {

		// arrange

		var clientBuilder = new EventHubClientBuilder();

		// act

		AzureEventHubsUtils.useConnectionString(clientBuilder, NAMESPACE, "keycloak");

		// assert

		try (var client = clientBuilder.buildProducerClient()) {
			assertThat(client.getEventHubName()).isEqualTo("keycloak");
			assertThat(client.getFullyQualifiedNamespace()).isEqualTo("events.servicebus.windows.net");
		}
	}

	@Test
	public void shouldUseTheEventHubOfTheConnectionStringWhenNoneIsGiven() {

		for (var eventHub : new String[] { null, "", " \t" }) {

			// arrange

			var clientBuilder = new EventHubClientBuilder();

			// act

			AzureEventHubsUtils.useConnectionString(clientBuilder, NAMESPACE + ";EntityPath=from-connection-string", eventHub);

			// assert

			try (var client = clientBuilder.buildProducerClient()) {
				assertThat(client.getEventHubName()).isEqualTo("from-connection-string");
				assertThat(client.getFullyQualifiedNamespace()).isEqualTo("events.servicebus.windows.net");
			}
		}
	}

	@Test
	public void shouldThrowWhenTheConnectionStringNamesAnotherEventHub() {

		// act

		var thrown = catchThrowable(() -> AzureEventHubsUtils.useConnectionString(new EventHubClientBuilder(), NAMESPACE + ";EntityPath=from-connection-string", "keycloak"));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalArgumentException.class).hasMessageContaining("from-connection-string").hasMessageContaining("keycloak");
	}

	@Test
	public void shouldThrowWhenTheConnectionStringIsNull() {

		// act

		var withoutEventHub = catchThrowable(() -> AzureEventHubsUtils.useConnectionString(new EventHubClientBuilder(), null, ""));
		var withEventHub = catchThrowable(() -> AzureEventHubsUtils.useConnectionString(new EventHubClientBuilder(), null, "keycloak"));

		// assert

		assertThat(withoutEventHub).isExactlyInstanceOf(NullPointerException.class).hasMessageContaining("connectionString");
		assertThat(withEventHub).isExactlyInstanceOf(NullPointerException.class).hasMessageContaining("connectionString");
	}

	@Test
	public void shouldThrowWhenTheClientBuilderIsNull() {

		// act

		var thrown = catchThrowable(() -> AzureEventHubsUtils.useConnectionString(null, NAMESPACE, "keycloak"));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("clientBuilder is required");
	}
}
