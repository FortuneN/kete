package io.github.fortunen.kete.unittests.utils.redisutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.Assertions.entry;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Set;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.testutils.HostileTextUtils;
import io.github.fortunen.kete.utils.RedisUtils;

public class createStreamFieldsTests {

	private static EventMessage createMessage(String body) {
		return new EventMessage("master", "evt-1", body.getBytes(StandardCharsets.UTF_8), "LOGIN", "application/json", null, "EVENT", null, "SUCCESS");
	}

	@Test
	public void shouldWriteTheCustomHeadersThenTheEvent() {

		// arrange

		var customHeaders = new LinkedHashMap<String, String>();
		customHeaders.put("z-source", "keycloak");
		customHeaders.put("a-größe", "\"é日\"\n${realm}");

		// act

		var fields = RedisUtils.createStreamFields(createMessage("{\"user\":\"é日\"}"), customHeaders.entrySet());

		// assert

		assertThat(fields).containsExactly(
			entry("z-source", "keycloak"),
			entry("a-größe", "\"é日\"\n${realm}"),
			entry("eventkind", "EVENT"),
			entry("eventtype", "LOGIN"),
			entry("contenttype", "application/json"),
			entry("body", "{\"user\":\"é日\"}")
		);
	}

	@Test
	public void shouldLetTheEventWinOverCustomHeaders() {

		// arrange

		var customHeaders = new LinkedHashMap<String, String>();
		customHeaders.put("body", "forged");
		customHeaders.put("contenttype", "forged");
		customHeaders.put("eventtype", "forged");
		customHeaders.put("eventkind", "forged");

		// act

		var fields = RedisUtils.createStreamFields(createMessage("{}"), customHeaders.entrySet());

		// assert

		assertThat(fields).containsOnly(
			entry("eventkind", "EVENT"),
			entry("eventtype", "LOGIN"),
			entry("contenttype", "application/json"),
			entry("body", "{}")
		);
	}

	@Test
	public void shouldKeepEveryTextInTheBody() {

		for (var text : HostileTextUtils.createTexts()) {

			// act

			var fields = RedisUtils.createStreamFields(createMessage(text), Set.of());

			// assert

			assertThat(fields).containsExactly(
				entry("eventkind", "EVENT"),
				entry("eventtype", "LOGIN"),
				entry("contenttype", "application/json"),
				entry("body", text)
			);
		}
	}

	@Test
	public void shouldThrowWhenMessageNull() {

		// act

		var thrown = catchThrowable(() -> RedisUtils.createStreamFields(null, Set.of()));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("message is required");
	}

	@Test
	public void shouldThrowWhenCustomHeadersNull() {

		// act

		var thrown = catchThrowable(() -> RedisUtils.createStreamFields(createMessage("{}"), null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("customHeaders is required");
	}
}
