package io.github.fortunen.kete.unittests.utils.natsutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.NatsUtils;

public class createHeadersTests {

	private static EventMessage createMessage(String kind, String eventType, String contentType) {
		return new EventMessage("master", "evt-1", new byte[0], eventType, contentType, null, kind, null, "SUCCESS");
	}

	@Test
	public void shouldAddTheEventToTheCustomHeaders() {

		// arrange

		var customHeaders = new LinkedHashMap<String, String>();
		customHeaders.put("X-Source", "keycloak");
		customHeaders.put("X-Text", "\"a\":\t${realm} \\");
		customHeaders.put("X-Empty", "");

		// act

		var headers = NatsUtils.createHeaders(createMessage("EVENT", "LOGIN", "application/json"), customHeaders.entrySet());

		// assert

		assertThat(headers.toMap()).isEqualTo(Map.of(
			"X-Source", List.of("keycloak"),
			"X-Text", List.of("\"a\":\t${realm} \\"),
			"X-Empty", List.of(""),
			"eventkind", List.of("EVENT"),
			"eventtype", List.of("LOGIN"),
			"contenttype", List.of("application/json")
		));
	}

	// NATS allows several values for a name, so a custom one must not stay beside the one of the event

	@Test
	public void shouldReplaceCustomHeadersWithTheNamesOfTheEvent() {

		// arrange

		var customHeaders = Map.of("eventkind", "forged", "eventtype", "forged", "contenttype", "forged");

		// act

		var headers = NatsUtils.createHeaders(createMessage("ADMIN_EVENT", "CREATE_USER", "text/csv"), customHeaders.entrySet());

		// assert

		assertThat(headers.toMap()).isEqualTo(Map.of(
			"eventkind", List.of("ADMIN_EVENT"),
			"eventtype", List.of("CREATE_USER"),
			"contenttype", List.of("text/csv")
		));
	}

	@Test
	public void shouldLeaveOutWhatTheEventDoesNotHave() {

		// act

		var headers = NatsUtils.createHeaders(createMessage(null, "LOGIN", null), Set.of());

		// assert

		assertThat(headers.toMap()).isEqualTo(Map.of("eventtype", List.of("LOGIN")));
	}

	// a line break would end the header and start another one, or the body

	@Test
	public void shouldRefuseALineBreakInAHeader() {

		for (var customHeader : List.of(Map.of("X-Source", "a\r\nX-Forged: b"), Map.of("X-Source", "a\nb"), Map.of("X-Source\r\nX-Forged", "a"))) {

			// act

			var thrown = catchThrowable(() -> NatsUtils.createHeaders(createMessage("EVENT", "LOGIN", "application/json"), customHeader.entrySet()));

			// assert

			assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("invalid character");
		}
	}

	@Test
	public void shouldThrowWhenMessageNull() {

		// act

		var thrown = catchThrowable(() -> NatsUtils.createHeaders(null, Set.of()));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("message is required");
	}

	@Test
	public void shouldThrowWhenCustomHeadersNull() {

		// act

		var thrown = catchThrowable(() -> NatsUtils.createHeaders(createMessage("EVENT", "LOGIN", "application/json"), null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("customHeaders is required");
	}
}
