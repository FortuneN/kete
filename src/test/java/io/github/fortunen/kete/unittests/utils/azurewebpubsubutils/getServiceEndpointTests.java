package io.github.fortunen.kete.unittests.utils.azurewebpubsubutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.AzureWebPubSubUtils;

public class getServiceEndpointTests {

	@Test
	public void shouldReturnTheEndpointWhereverItStands() {

		// act & assert

		assertThat(AzureWebPubSubUtils.getServiceEndpoint("Endpoint=https://events.webpubsub.azure.com;AccessKey=c2VjcmV0;Version=1.0;")).isEqualTo("https://events.webpubsub.azure.com");
		assertThat(AzureWebPubSubUtils.getServiceEndpoint("AccessKey=c2VjcmV0;Version=1.0;Endpoint=http://localhost:8080")).isEqualTo("http://localhost:8080");
	}

	@Test
	public void shouldThrowWhenThereIsNoEndpoint() {

		for (var connectionString : new String[] { "", ";", "AccessKey=c2VjcmV0;Version=1.0;", "https://events.webpubsub.azure.com" }) {

			// act

			var thrown = catchThrowable(() -> AzureWebPubSubUtils.getServiceEndpoint(connectionString));

			// assert

			assertThat(thrown).as(connectionString).isExactlyInstanceOf(IllegalStateException.class).hasMessage("connection-string does not contain an Endpoint");
		}
	}

	@Test
	public void shouldThrowWhenTheConnectionStringIsNull() {

		// act

		var thrown = catchThrowable(() -> AzureWebPubSubUtils.getServiceEndpoint(null));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("connectionString is required");
	}

	// the client reads the port from a setting of its own as well

	@Test
	public void shouldUseThePortOfTheConnectionString() {

		// act & assert

		assertThat(AzureWebPubSubUtils.getServiceEndpoint("Endpoint=http://localhost;Port= 8080 ;AccessKey=c2VjcmV0;")).isEqualTo("http://localhost:8080");
		assertThat(AzureWebPubSubUtils.getServiceEndpoint("Port=8080;Endpoint=http://localhost:9090;AccessKey=c2VjcmV0;")).isEqualTo("http://localhost:8080");
		assertThat(AzureWebPubSubUtils.getServiceEndpoint("Endpoint=http://localhost:9090;Port=;AccessKey=c2VjcmV0;")).isEqualTo("http://localhost:9090");
	}
}
