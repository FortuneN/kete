package io.github.fortunen.kete.unittests.utils.awsutils;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.AwsUtils;
import uk.org.webcompere.systemstubs.environment.EnvironmentVariables;

public class resolveRegionTests {

	// =========================================================================
	// Config region takes priority
	// =========================================================================

	@Test
	public void shouldReturnConfigRegionWhenSet() {

		// arrange

		var map = new HashMap<String, Object>();
		map.put("region", "eu-west-1");
		var configuration = new MapConfiguration(map);

		// act

		var result = AwsUtils.resolveRegion(configuration);

		// assert

		assertThat(result).isEqualTo("eu-west-1");
	}

	@Test
	public void shouldTrimConfigRegion() {

		// arrange

		var map = new HashMap<String, Object>();
		map.put("region", "  us-east-1  ");
		var configuration = new MapConfiguration(map);

		// act

		var result = AwsUtils.resolveRegion(configuration);

		// assert

		assertThat(result).isEqualTo("us-east-1");
	}

	// =========================================================================
	// Config region missing / blank — falls back to environment
	// =========================================================================

	@Test
	public void shouldFallBackToEnvironmentWhenConfigRegionIsEmpty() throws Exception {

		// arrange

		var map = new HashMap<String, Object>();
		map.put("region", "");
		var configuration = new MapConfiguration(map);
		var environment = new EnvironmentVariables("AWS_REGION", "eu-west-1", "AWS_DEFAULT_REGION", "us-east-1");

		// act

		var result = environment.execute(() -> AwsUtils.resolveRegion(configuration));

		// assert

		assertThat(result).isEqualTo("eu-west-1");
	}

	@Test
	public void shouldFallBackToEnvironmentWhenConfigRegionIsBlank() throws Exception {

		// arrange

		var map = new HashMap<String, Object>();
		map.put("region", "   ");
		var configuration = new MapConfiguration(map);
		var environment = new EnvironmentVariables("AWS_REGION", "eu-west-1", "AWS_DEFAULT_REGION", "us-east-1");

		// act

		var result = environment.execute(() -> AwsUtils.resolveRegion(configuration));

		// assert

		assertThat(result).isEqualTo("eu-west-1");
	}

	@Test
	public void shouldFallBackToEnvironmentWhenConfigRegionIsMissing() throws Exception {

		// arrange

		var map = new HashMap<String, Object>();
		var configuration = new MapConfiguration(map);
		var environment = new EnvironmentVariables("AWS_REGION", "eu-west-1", "AWS_DEFAULT_REGION", "us-east-1");

		// act

		var result = environment.execute(() -> AwsUtils.resolveRegion(configuration));

		// assert

		assertThat(result).isEqualTo("eu-west-1");
	}

	@Test
	public void shouldPreferConfigRegionOverEnvironment() throws Exception {

		// arrange

		var map = new HashMap<String, Object>();
		map.put("region", "af-south-1");
		var configuration = new MapConfiguration(map);
		var environment = new EnvironmentVariables("AWS_REGION", "eu-west-1", "AWS_DEFAULT_REGION", "us-east-1");

		// act

		var result = environment.execute(() -> AwsUtils.resolveRegion(configuration));

		// assert

		assertThat(result).isEqualTo("af-south-1");
	}

	@Test
	public void shouldFallBackToDefaultRegionWhenRegionVariableIsBlank() throws Exception {

		// arrange

		var map = new HashMap<String, Object>();
		var configuration = new MapConfiguration(map);
		var environment = new EnvironmentVariables("AWS_REGION", "   ", "AWS_DEFAULT_REGION", "us-east-1");

		// act

		var result = environment.execute(() -> AwsUtils.resolveRegion(configuration));

		// assert

		assertThat(result).isEqualTo("us-east-1");
	}

	@Test
	public void shouldReturnNullWhenNoRegionIsSet() throws Exception {

		// arrange

		var map = new HashMap<String, Object>();
		var configuration = new MapConfiguration(map);
		var environment = new EnvironmentVariables("AWS_REGION", null, "AWS_DEFAULT_REGION", null);

		// act

		var result = environment.execute(() -> AwsUtils.resolveRegion(configuration));

		// assert

		assertThat(result).isNull();
	}
}
