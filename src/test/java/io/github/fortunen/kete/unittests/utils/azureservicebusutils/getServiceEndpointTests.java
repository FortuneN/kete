package io.github.fortunen.kete.unittests.utils.azureservicebusutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.AzureServiceBusUtils.ServiceEndpoint;
import io.github.fortunen.kete.utils.AzureServiceBusUtils;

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

	// the emulator speaks AMQP without TLS

	@Test
	public void shouldUseThePortOfPlainAmqpForTheEmulator() {

		// act & assert

		assertThat(AzureServiceBusUtils.getServiceEndpoint("", "Endpoint=sb://localhost;UseDevelopmentEmulator=true;", "")).isEqualTo(new ServiceEndpoint("localhost", 5672));
		assertThat(AzureServiceBusUtils.getServiceEndpoint("", "Endpoint=sb://localhost;UseDevelopmentEmulator= TRUE ;", "")).isEqualTo(new ServiceEndpoint("localhost", 5672));
		assertThat(AzureServiceBusUtils.getServiceEndpoint("", "Endpoint=sb://localhost:15672;UseDevelopmentEmulator=true;", "")).isEqualTo(new ServiceEndpoint("localhost", 15672));
		assertThat(AzureServiceBusUtils.getServiceEndpoint("", "Endpoint=sb://localhost;UseDevelopmentEmulator=false;", "")).isEqualTo(new ServiceEndpoint("localhost", 5671));
	}

	@Test
	public void shouldUnderstandAnEndpointWithoutAScheme() {

		// act

		var result = AzureServiceBusUtils.getServiceEndpoint("", "Endpoint= namespace.servicebus.windows.net ;SharedAccessKey=c2VjcmV0", "");

		// assert

		assertThat(result).isEqualTo(new ServiceEndpoint("namespace.servicebus.windows.net", 5671));
	}

	@Test
	public void shouldThrowWhenJavaFindsNoHost() {

		// act

		var ofCustomEndpoint = catchThrowable(() -> AzureServiceBusUtils.getServiceEndpoint("http://service_bus:5672", "", ""));
		var ofConnectionString = catchThrowable(() -> AzureServiceBusUtils.getServiceEndpoint("", "Endpoint=sb://service_bus;SharedAccessKey=c2VjcmV0", ""));

		// assert

		assertThat(ofCustomEndpoint).isInstanceOf(IllegalStateException.class).hasMessage("'http://service_bus:5672' must have a host name of letters, digits, '-' and '.' (an underscore is not allowed)");
		assertThat(ofConnectionString).isInstanceOf(IllegalStateException.class).hasMessage("'sb://service_bus' must have a host name of letters, digits, '-' and '.' (an underscore is not allowed)");
	}
}
