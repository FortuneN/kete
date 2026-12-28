package io.github.fortunen.kete.unittests.utils.stomputils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.StompUtils;

public class createHeadersTests {

	private static EventMessage createMessage(byte[] body) {
		return new EventMessage("test-realm", "evt-001", body, "LOGIN", "application/json", null, Constants.EVENT, null, "success");
	}

	@Test
	public void shouldDescribeTheEventAndAskForAReceipt() {

		// act

		var headers = StompUtils.createHeaders(createMessage(new byte[] { 1, 2, 3 }), Set.of(Map.entry("X-Source", "keycloak")), true);

		// assert

		assertThat(headers).isEqualTo(Map.of("X-Source", "keycloak", "content-type", "application/json", "content-length", "3", "eventkind", "EVENT", "eventtype", "LOGIN", "receipt", "evt-001"));
	}

	@Test
	public void shouldNotAskForAReceiptWhenSwitchedOff() {

		// act

		var headers = StompUtils.createHeaders(createMessage(new byte[] { 1, 2, 3 }), Set.of(), false);

		// assert

		assertThat(headers).isEqualTo(Map.of("content-type", "application/json", "content-length", "3", "eventkind", "EVENT", "eventtype", "LOGIN"));
	}

	@Test
	public void shouldCountBytesAndNotCharacters() {

		// arrange

		var text = "\u00DF\uD83D\uDE00";

		// act

		var headers = StompUtils.createHeaders(createMessage(text.getBytes(StandardCharsets.UTF_8)), Set.of(), false);

		// assert - two bytes and four bytes

		assertThat(headers).containsEntry("content-length", "6");
	}

	@Test
	public void shouldSayThatAnEmptyBodyIsEmpty() {

		// act

		var headers = StompUtils.createHeaders(createMessage(new byte[0]), Set.of(), false);

		// assert

		assertThat(headers).containsEntry("content-length", "0");
	}

	@Test
	public void shouldPreferTheHeadersOfTheEvent() {

		// arrange

		var customHeaders = Set.of(
			Map.entry("receipt", "fake"),
			Map.entry("eventkind", "fake"),
			Map.entry("eventtype", "fake"),
			Map.entry("content-type", "fake"),
			Map.entry("content-length", "9999"),
			Map.entry("Content-Length", "another header"));

		// act

		var headers = StompUtils.createHeaders(createMessage(new byte[] { 1, 2, 3 }), customHeaders, true);

		// assert

		assertThat(headers).isEqualTo(Map.of("content-type", "application/json", "content-length", "3", "eventkind", "EVENT", "eventtype", "LOGIN", "receipt", "evt-001", "Content-Length", "another header"));
	}

	@Test
	public void shouldThrowWhenMessageNull() {

		// act

		var thrown = catchThrowable(() -> StompUtils.createHeaders(null, Set.of(), true));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("message is required");
	}

	@Test
	public void shouldThrowWhenCustomHeadersNull() {

		// act

		var thrown = catchThrowable(() -> StompUtils.createHeaders(createMessage(new byte[] { 1 }), null, true));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("customHeaders is required");
	}
}
