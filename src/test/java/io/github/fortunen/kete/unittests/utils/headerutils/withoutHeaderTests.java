package io.github.fortunen.kete.unittests.utils.headerutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.HeaderUtils;

public class withoutHeaderTests {

	@Test
	public void shouldLeaveOutTheHeaderHoweverItIsWritten() {

		for (var name : new String[] { "Authorization", "authorization", "AUTHORIZATION", "aUTHORIZATION" }) {

			// act

			var headers = HeaderUtils.withoutHeader(Map.of(name, "mine", "X-Source", "keycloak"), "Authorization");

			// assert

			assertThat(headers).as(name).isEqualTo(Map.of("X-Source", "keycloak"));
		}
	}

	@Test
	public void shouldLeaveOutEveryWayOfWritingAtOnce() {

		// act

		var headers = HeaderUtils.withoutHeader(Map.of("Authorization", "1", "authorization", "2", "AUTHORIZATION", "3"), "authorization");

		// assert

		assertThat(headers).isEmpty();
	}

	@Test
	public void shouldKeepHeadersWithSimilarNames() {

		// arrange

		var customHeaders = Map.of("Proxy-Authorization", "1", "X-Authorization", "2", "Authorization2", "3", " Authorization", "4");

		// act

		var headers = HeaderUtils.withoutHeader(customHeaders, "Authorization");

		// assert

		assertThat(headers).isEqualTo(customHeaders);
	}

	@Test
	public void shouldReturnACopyThatCanBeExtended() {

		// arrange

		var customHeaders = new HashMap<>(Map.of("Authorization", "mine", "X-Source", "keycloak"));

		// act

		var headers = HeaderUtils.withoutHeader(customHeaders, "Authorization");
		headers.put("Authorization", "Bearer token");

		// assert

		assertThat(headers).isEqualTo(Map.of("Authorization", "Bearer token", "X-Source", "keycloak"));
		assertThat(customHeaders).isEqualTo(Map.of("Authorization", "mine", "X-Source", "keycloak"));
	}

	@Test
	public void shouldThrowWhenAnArgumentIsNull() {

		// act

		var withoutHeaders = catchThrowable(() -> HeaderUtils.withoutHeader(null, "Authorization"));
		var withoutName = catchThrowable(() -> HeaderUtils.withoutHeader(Map.of(), null));

		// assert

		assertThat(withoutHeaders).isInstanceOf(IllegalStateException.class).hasMessage("customHeaders is required");
		assertThat(withoutName).isInstanceOf(IllegalStateException.class).hasMessage("name is required");
	}
}
