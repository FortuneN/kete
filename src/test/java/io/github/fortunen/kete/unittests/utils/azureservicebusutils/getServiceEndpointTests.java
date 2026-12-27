package io.github.fortunen.kete.unittests.utils.azureservicebusutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.AzureServiceBusUtils;
import io.github.fortunen.kete.utils.AzureServiceBusUtils.ServiceEndpoint;

public class getServiceEndpointTests {

	private static final String NAMESPACE = "namespace.servicebus.windows.net";
	private static final String CONNECTION_STRING = "Endpoint=sb://connection.servicebus.windows.net/;SharedAccessKeyName=send;SharedAccessKey=c2VjcmV0";

	@Test
	public void shouldPreferTheCustomEndpointToEverythingElse() {

		// act

		var result = AzureServiceBusUtils.getServiceEndpoint("http://emulator:15672", CONNECTION_STRING, NAMESPACE);

		// assert

		assertThat(result).isEqualTo(new ServiceEndpoint("emulator", 15672));
	}

	@Test
	public void shouldUseThePortOfPlainAmqpForACustomEndpointWithoutAPort() {

		// act

		var result = AzureServiceBusUtils.getServiceEndpoint("https://emulator/path", "", "");

		// assert

		assertThat(result).isEqualTo(new ServiceEndpoint("emulator", 5672));
	}

	@Test
	public void shouldPreferTheConnectionStringToTheNamespace() {

		for (var customEndpointAddress : new String[] { null, "", " \t" }) {

			// act

			var result = AzureServiceBusUtils.getServiceEndpoint(customEndpointAddress, CONNECTION_STRING, NAMESPACE);

			// assert

			assertThat(result).isEqualTo(new ServiceEndpoint("connection.servicebus.windows.net", 5671));
		}
	}

	@Test
	public void shouldUseThePortOfTheConnectionString() {

		// act

		var result = AzureServiceBusUtils.getServiceEndpoint("", "SharedAccessKeyName=send;SharedAccessKey=c2VjcmV0;Endpoint=sb://localhost:15671", "");

		// assert

		assertThat(result).isEqualTo(new ServiceEndpoint("localhost", 15671));
	}

	@Test
	public void shouldUseTheNamespaceWhenThereIsNothingElse() {

		for (var connectionString : new String[] { null, "", " \t" }) {

			// act

			var result = AzureServiceBusUtils.getServiceEndpoint("", connectionString, NAMESPACE);

			// assert

			assertThat(result).isEqualTo(new ServiceEndpoint(NAMESPACE, 5671));
		}
	}

	@Test
	public void shouldKeepAnAddressInsteadOfAName() {

		// act & assert

		assertThat(AzureServiceBusUtils.getServiceEndpoint("http://127.0.0.1:1", "", "")).isEqualTo(new ServiceEndpoint("127.0.0.1", 1));
		assertThat(AzureServiceBusUtils.getServiceEndpoint("http://[::1]:65535", "", "")).isEqualTo(new ServiceEndpoint("[::1]", 65535));
	}

	@Test
	public void shouldThrowWhenTheConnectionStringHasNoEndpoint() {

		// act

		var thrown = catchThrowable(() -> AzureServiceBusUtils.getServiceEndpoint("", "SharedAccessKeyName=send;SharedAccessKey=c2VjcmV0", NAMESPACE));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("connection-string must contain an Endpoint");
	}

	@Test
	public void shouldThrowWhenTheEndpointIsMalformed() {

		// act

		var ofCustomEndpoint = catchThrowable(() -> AzureServiceBusUtils.getServiceEndpoint("http://my emulator", "", ""));
		var ofConnectionString = catchThrowable(() -> AzureServiceBusUtils.getServiceEndpoint("", "Endpoint=sb://my namespace/;SharedAccessKey=c2VjcmV0", ""));

		// assert

		assertThat(ofCustomEndpoint).isExactlyInstanceOf(IllegalArgumentException.class).hasMessageContaining("http://my emulator");
		assertThat(ofConnectionString).isExactlyInstanceOf(IllegalArgumentException.class).hasMessageContaining("sb://my namespace/");
	}
}
