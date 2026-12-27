package io.github.fortunen.kete.unittests.utils.awsutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.HashMap;
import java.util.Map;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.AwsUtils;

public class getAccountIdTests {

	private static final String MESSAGE = "account-id is required when connecting to real AWS (endpoint-url not set)";

	private MapConfiguration configure(String accountId) {
		return new MapConfiguration(new HashMap<>(Map.of("account-id", accountId)));
	}

	@Test
	public void shouldReturnTheConfiguredAccountForTheRealAws() {

		// act

		var result = AwsUtils.getAccountId(configure(" 123456789012 "), "");

		// assert

		assertThat(result).isEqualTo("123456789012");
	}

	@Test
	public void shouldReturnTheConfiguredAccountForAnEmulatorAsWell() {

		// act

		var result = AwsUtils.getAccountId(configure("123456789012"), "http://localstack:4566");

		// assert

		assertThat(result).isEqualTo("123456789012");
	}

	@Test
	public void shouldReturnTheAccountOfEmulatorsWhenNoneIsConfigured() {

		// act

		var result = AwsUtils.getAccountId(new MapConfiguration(new HashMap<>()), "http://localstack:4566");

		// assert

		assertThat(result).isEqualTo("000000000000");
	}

	@Test
	public void shouldReturnTheAccountOfEmulatorsWhenTheConfiguredOneIsBlank() {

		// act

		var result = AwsUtils.getAccountId(configure("  "), "http://localstack:4566");

		// assert

		assertThat(result).isEqualTo("000000000000");
	}

	@Test
	public void shouldThrowForTheRealAwsWhenNoneIsConfigured() {

		// act

		var thrown = catchThrowable(() -> AwsUtils.getAccountId(new MapConfiguration(new HashMap<>()), ""));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage(MESSAGE);
	}

	@Test
	public void shouldThrowForTheRealAwsWhenTheConfiguredOneIsBlank() {

		// act

		var thrown = catchThrowable(() -> AwsUtils.getAccountId(configure(" \t"), "  "));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage(MESSAGE);
	}

	@Test
	public void shouldTreatAMissingEndpointUrlAsTheRealAws() {

		// act

		var thrown = catchThrowable(() -> AwsUtils.getAccountId(new MapConfiguration(new HashMap<>()), null));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage(MESSAGE);
	}

	@Test
	public void shouldThrowWhenTheConfigurationIsNull() {

		// act

		var thrown = catchThrowable(() -> AwsUtils.getAccountId(null, "http://localstack:4566"));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("configuration is required");
	}
}
