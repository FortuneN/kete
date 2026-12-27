package io.github.fortunen.kete.unittests.utils.azureutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.AzureUtils;

class requireEndpointTests {

	@Test
	void shouldReturnTheEndpoint() {

		// act

		var result = AzureUtils.requireEndpoint("https://events.queue.core.windows.net", "managed-identity");

		// assert

		assertThat(result).isEqualTo("https://events.queue.core.windows.net");
	}

	@Test
	void shouldThrowWhenTheEndpointIsMissing() {

		for (var endpoint : new String[] { null, "", " \t" }) {

			// act

			var thrown = catchThrowable(() -> AzureUtils.requireEndpoint(endpoint, "managed-identity"));

			// assert

			assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("endpoint is required when authentication-type is 'managed-identity'");
		}
	}

	@Test
	void shouldThrowWhenTheEndpointIsNoAbsoluteUrl() {

		for (var endpoint : new String[] { "events.queue.core.windows.net", "//events", "/events", "https://events queue", "https://${realm}" }) {

			// act

			var thrown = catchThrowable(() -> AzureUtils.requireEndpoint(endpoint, "default-azure-credential"));

			// assert

			assertThat(thrown).as(endpoint).isExactlyInstanceOf(IllegalStateException.class).hasMessage("endpoint must be a valid absolute URL");
		}
	}
}
