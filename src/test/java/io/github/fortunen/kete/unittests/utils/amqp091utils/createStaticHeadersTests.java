package io.github.fortunen.kete.unittests.utils.amqp091utils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.Assertions.entry;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.testutils.HostileTextUtils;
import io.github.fortunen.kete.utils.Amqp091Utils;

public class createStaticHeadersTests {

	@Test
	public void shouldTakeOverEveryHeader() {

		// arrange

		var customHeaders = Set.of(Map.entry("X-Source", "keycloak"), Map.entry("X-Environment", "production"));

		// act

		var headers = Amqp091Utils.createStaticHeaders(customHeaders);

		// assert

		assertThat(headers).containsOnly(entry("X-Source", "keycloak"), entry("X-Environment", "production"));
	}

	@Test
	public void shouldKeepNamesAndValuesUnchanged() {

		// arrange

		var customHeaders = new HashMap<String, String>();

		for (var text : HostileTextUtils.createTexts()) {
			customHeaders.put(text, text);
		}

		// act

		var headers = Amqp091Utils.createStaticHeaders(customHeaders.entrySet());

		// assert

		assertThat(headers).isEqualTo(customHeaders);
	}

	@Test
	public void shouldReturnNoHeadersWhenThereAreNone() {

		// act

		var headers = Amqp091Utils.createStaticHeaders(Set.of());

		// assert

		assertThat(headers).isEmpty();
	}

	@Test
	public void shouldNotFollowLaterChangesOfTheConfiguredHeaders() {

		// arrange

		var customHeaders = new HashMap<>(Map.of("X-Source", "keycloak"));
		var headers = Amqp091Utils.createStaticHeaders(customHeaders.entrySet());

		// act

		customHeaders.put("X-Source", "changed");
		customHeaders.put("X-Environment", "production");

		// assert

		assertThat(headers).containsOnly(entry("X-Source", "keycloak"));
	}

	@Test
	public void shouldThrowWhenCustomHeadersNull() {

		// act

		var thrown = catchThrowable(() -> Amqp091Utils.createStaticHeaders(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("customHeaders is required");
	}
}
