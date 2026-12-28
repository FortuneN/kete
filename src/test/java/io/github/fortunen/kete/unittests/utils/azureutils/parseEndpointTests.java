package io.github.fortunen.kete.unittests.utils.azureutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.AzureUtils;

public class parseEndpointTests {

	@Test
	public void shouldKeepTheScheme() {

		for (var endpoint : new String[] { "sb://namespace.servicebus.windows.net/", "http://localhost:5672", "https://emulator/path" }) {

			// act

			var uri = AzureUtils.parseEndpoint(endpoint);

			// assert

			assertThat(uri).hasToString(endpoint);
		}
	}

	@Test
	public void shouldAddTheSchemeOfServiceBus() {

		// act

		var uri = AzureUtils.parseEndpoint("localhost:15672");

		// assert

		assertThat(uri).hasToString("sb://localhost:15672").hasHost("localhost").hasPort(15672);
	}

	@Test
	public void shouldThrowWhenEndpointNull() {

		// act

		var thrown = catchThrowable(() -> AzureUtils.parseEndpoint(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("endpoint is required");
	}
}
