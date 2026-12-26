package io.github.fortunen.kete.unittests.utils.azureutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.AzureUtils;

class getResponseTimeoutTests {

	@Test
	void shouldReturnTheConfiguredLimit() {

		// arrange

		var configuration = new MapConfiguration(new HashMap<>(Map.of("response-timeout-seconds", "15")));

		// act

		var responseTimeout = AzureUtils.getResponseTimeout(configuration);

		// assert

		assertThat(responseTimeout).isEqualTo(Duration.ofSeconds(15));
	}

	@Test
	void shouldLeaveTheLimitToTheAzureSdkWhenOnlyTheOtherTimeoutIsConfigured() {

		// arrange

		var configuration = new MapConfiguration(new HashMap<>(Map.of("timeout-seconds", "15")));

		// act

		var responseTimeout = AzureUtils.getResponseTimeout(configuration);

		// assert

		assertThat(responseTimeout).isNull();
	}

	@Test
	void shouldThrowWhenTheLimitIsZero() {

		// arrange

		var configuration = new MapConfiguration(new HashMap<>(Map.of("response-timeout-seconds", "0")));

		// act

		var thrown = catchThrowable(() -> AzureUtils.getResponseTimeout(configuration));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("response-timeout-seconds must be positive");
	}

	@Test
	void shouldThrowWhenTheLimitIsNegative() {

		// arrange

		var configuration = new MapConfiguration(new HashMap<>(Map.of("response-timeout-seconds", "-1")));

		// act

		var thrown = catchThrowable(() -> AzureUtils.getResponseTimeout(configuration));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("response-timeout-seconds must be positive");
	}
}
