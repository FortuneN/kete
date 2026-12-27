package io.github.fortunen.kete.unittests.utils.awsutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.HashMap;
import java.util.Map;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.AwsUtils;
import uk.org.webcompere.systemstubs.environment.EnvironmentVariables;

public class requireRegionTests {

	private static final String MESSAGE = "region is required — set the 'region' config property or the AWS_REGION / AWS_DEFAULT_REGION environment variable";

	private MapConfiguration configure(String region) {
		return new MapConfiguration(new HashMap<>(Map.of("region", region)));
	}

	@Test
	public void shouldReturnTheConfiguredRegion() throws Exception {

		// arrange

		var environment = new EnvironmentVariables("AWS_REGION", "us-east-1", "AWS_DEFAULT_REGION", "us-east-2");

		// act

		var result = environment.execute(() -> AwsUtils.requireRegion(configure(" eu-west-1 ")));

		// assert

		assertThat(result).isEqualTo("eu-west-1");
	}

	@Test
	public void shouldReturnTheRegionOfTheEnvironment() throws Exception {

		// arrange

		var environment = new EnvironmentVariables("AWS_REGION", "us-east-1", "AWS_DEFAULT_REGION", "us-east-2");

		// act

		var result = environment.execute(() -> AwsUtils.requireRegion(configure(" ")));

		// assert

		assertThat(result).isEqualTo("us-east-1");
	}

	@Test
	public void shouldReturnTheDefaultRegionOfTheEnvironment() throws Exception {

		// arrange

		var environment = new EnvironmentVariables("AWS_REGION", "", "AWS_DEFAULT_REGION", "us-east-2");

		// act

		var result = environment.execute(() -> AwsUtils.requireRegion(new MapConfiguration(new HashMap<>())));

		// assert

		assertThat(result).isEqualTo("us-east-2");
	}

	@Test
	public void shouldThrowWhenThereIsNoRegionAnywhere() throws Exception {

		// arrange

		var environment = new EnvironmentVariables("AWS_REGION", null, "AWS_DEFAULT_REGION", null);

		// act

		var thrown = environment.execute(() -> catchThrowable(() -> AwsUtils.requireRegion(new MapConfiguration(new HashMap<>()))));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage(MESSAGE);
	}

	@Test
	public void shouldThrowWhenEveryRegionIsBlank() throws Exception {

		// arrange

		var environment = new EnvironmentVariables("AWS_REGION", " ", "AWS_DEFAULT_REGION", "\t");

		// act

		var thrown = environment.execute(() -> catchThrowable(() -> AwsUtils.requireRegion(configure("\n"))));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage(MESSAGE);
	}
}
