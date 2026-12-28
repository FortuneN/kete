package io.github.fortunen.kete.unittests.utils.azureutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.AzureUtils;

public class requireEndpointHostTests {

	// a missing endpoint is left to the Azure clients, which have a clear message for it

	@Test
	public void shouldAcceptEveryEndpointWithAHost() {

		for (var connectionString : new String[] { "Endpoint=sb://namespace.servicebus.windows.net/;SharedAccessKey=c2VjcmV0", "Endpoint= sb://127.0.0.1:5672 ;", "Endpoint=sb://[::1]", "Endpoint=emulator", "SharedAccessKey=c2VjcmV0", "Endpoint=;SharedAccessKey=c2VjcmV0", "Endpoint= " }) {

			// act

			var thrown = catchThrowable(() -> AzureUtils.requireEndpointHost(connectionString));

			// assert

			assertThat(thrown).as(connectionString).isNull();
		}
	}

	// Docker Compose allows an underscore in the name of a service, Java not in the name of a host

	@Test
	public void shouldThrowWhenJavaFindsNoHost() {

		for (var endpoint : new String[] { "sb://service_bus", "sb://service_bus:5672/", "service_bus", "sb:///" }) {

			// act

			var thrown = catchThrowable(() -> AzureUtils.requireEndpointHost("Endpoint=" + endpoint + ";SharedAccessKey=c2VjcmV0"));

			// assert

			assertThat(thrown).as(endpoint).isInstanceOf(IllegalStateException.class).hasMessage("the Endpoint in connection-string must have a host name of letters, digits, '-' and '.' (an underscore is not allowed)");
		}
	}
}
