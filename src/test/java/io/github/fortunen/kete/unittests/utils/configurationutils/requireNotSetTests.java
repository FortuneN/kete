package io.github.fortunen.kete.unittests.utils.configurationutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.HashMap;
import java.util.Map;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.ConfigurationUtils;

public class requireNotSetTests {

	private static final String REASON = "cannot be set for aws-sqs destinations";

	private MapConfiguration configure(Map<String, Object> settings) {
		return new MapConfiguration(new HashMap<>(settings));
	}

	@Test
	public void shouldAcceptSettingsThatAreMissingEmptyOrBlank() {

		// arrange

		var configuration = configure(Map.of("queue", "events", "topic", "", "stream", " \t\n "));

		// act & assert

		assertThatCode(() -> ConfigurationUtils.requireNotSet(configuration, REASON, "topic", "stream", "partition-key")).doesNotThrowAnyException();
	}

	@Test
	public void shouldAcceptEverythingWhenNoKeyIsGiven() {

		// arrange

		var configuration = configure(Map.of("queue", "events"));

		// act & assert

		assertThatCode(() -> ConfigurationUtils.requireNotSet(configuration, REASON)).doesNotThrowAnyException();
	}

	@Test
	public void shouldThrowWhenTheOnlyKeyIsSet() {

		// arrange

		var configuration = configure(Map.of("topic", "events"));

		// act

		var thrown = catchThrowable(() -> ConfigurationUtils.requireNotSet(configuration, REASON, "topic"));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("'topic' cannot be set for aws-sqs destinations");
	}

	@Test
	public void shouldThrowWhenOnlyTheLastKeyIsSet() {

		// arrange

		var configuration = configure(Map.of("partition-key", " ${realm} "));

		// act

		var thrown = catchThrowable(() -> ConfigurationUtils.requireNotSet(configuration, REASON, "topic", "stream", "partition-key"));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("'partition-key' cannot be set for aws-sqs destinations");
	}

	@Test
	public void shouldNameTheFirstOfSeveralKeysInTheGivenOrder() {

		// arrange

		var configuration = configure(Map.of("topic", "events", "stream", "events"));

		// act

		var thrown = catchThrowable(() -> ConfigurationUtils.requireNotSet(configuration, REASON, "partition-key", "stream", "topic"));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("'stream' cannot be set for aws-sqs destinations");
	}

	@Test
	public void shouldRecogniseValuesThatAreNoText() {

		// arrange

		var configuration = configure(Map.of("enabled", false, "count", 0));

		// act

		var ofEnabled = catchThrowable(() -> ConfigurationUtils.requireNotSet(configuration, REASON, "enabled"));
		var ofCount = catchThrowable(() -> ConfigurationUtils.requireNotSet(configuration, REASON, "count"));

		// assert

		assertThat(ofEnabled).isExactlyInstanceOf(IllegalStateException.class).hasMessage("'enabled' cannot be set for aws-sqs destinations");
		assertThat(ofCount).isExactlyInstanceOf(IllegalStateException.class).hasMessage("'count' cannot be set for aws-sqs destinations");
	}

	@Test
	public void shouldThrowWhenTheConfigurationIsNull() {

		// act

		var thrown = catchThrowable(() -> ConfigurationUtils.requireNotSet(null, REASON, "topic"));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("configuration is required");
	}

	@Test
	public void shouldThrowWhenTheKeysAreNull() {

		// act

		var thrown = catchThrowable(() -> ConfigurationUtils.requireNotSet(configure(Map.of()), REASON, (String[]) null));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("keys is required");
	}
}
