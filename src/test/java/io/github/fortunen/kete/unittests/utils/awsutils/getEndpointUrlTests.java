package io.github.fortunen.kete.unittests.utils.awsutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.HashMap;
import java.util.Map;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.AwsUtils;

public class getEndpointUrlTests {

	private MapConfiguration configure(String endpointUrl) {
		return new MapConfiguration(new HashMap<>(Map.of("endpoint-url", endpointUrl)));
	}

	@Test
	public void shouldReturnTheConfiguredUrlWithoutTheSpaceAroundIt() {

		// act

		var result = AwsUtils.getEndpointUrl(configure("  http://localstack:4566/base?x=%20y \n"));

		// assert

		assertThat(result).isEqualTo("http://localstack:4566/base?x=%20y");
	}

	@Test
	public void shouldReturnBlankWhenNotConfigured() {

		// act

		var result = AwsUtils.getEndpointUrl(new MapConfiguration(new HashMap<>()));

		// assert

		assertThat(result).isEmpty();
	}

	@Test
	public void shouldReturnBlankWhenConfiguredAsBlank() {

		// act

		var result = AwsUtils.getEndpointUrl(configure(" \t "));

		// assert

		assertThat(result).isEmpty();
	}

	@Test
	public void shouldThrowWhenTheUrlIsNotAbsolute() {

		// act

		var thrown = catchThrowable(() -> AwsUtils.getEndpointUrl(configure("//localstack:4566")));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("endpoint-url must be a valid absolute URL");
	}

	@Test
	public void shouldThrowWhenTheUrlIsMalformed() {

		// act

		var thrown = catchThrowable(() -> AwsUtils.getEndpointUrl(configure("http://local stack:4566")));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("endpoint-url must be a valid absolute URL");
	}

	@Test
	public void shouldThrowWhenTheConfigurationIsNull() {

		// act

		var thrown = catchThrowable(() -> AwsUtils.getEndpointUrl(null));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("configuration is required");
	}
}
