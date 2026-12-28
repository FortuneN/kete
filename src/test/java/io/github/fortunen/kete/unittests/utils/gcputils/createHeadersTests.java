package io.github.fortunen.kete.unittests.utils.gcputils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.GcpUtils;

public class createHeadersTests {

	private EventMessage createMessage() {
		return new EventMessage("master", "event-1", new byte[0], "USER_CREATE", "application/json", "USER", Constants.ADMIN_EVENT, "CREATE", Constants.SUCCESS);
	}

	@Test
	public void shouldReturnTheHeadersOfTheEvent() {

		// act

		var result = GcpUtils.createHeaders(createMessage(), Set.of());

		// assert

		assertThat(result).isEqualTo(Map.of("eventkind", "ADMIN_EVENT", "eventtype", "USER_CREATE", "contenttype", "application/json"));
	}

	@Test
	public void shouldAddTheCustomHeadersAsTheyAre() {

		// arrange

		var customHeaders = Map.of("x-source", "keycloak", "x-empty", "", "x-text", "\"a\" 'b'\r\n\u20AC ${realm}").entrySet();

		// act

		var result = GcpUtils.createHeaders(createMessage(), customHeaders);

		// assert

		assertThat(result).isEqualTo(Map.of(
			"eventkind", "ADMIN_EVENT",
			"eventtype", "USER_CREATE",
			"contenttype", "application/json",
			"x-source", "keycloak",
			"x-empty", "",
			"x-text", "\"a\" 'b'\r\n\u20AC ${realm}"));
	}

	@Test
	public void shouldPreferTheHeadersOfTheEventToCustomOnes() {

		// arrange

		var customHeaders = Map.of("eventkind", "forged", "eventtype", "forged", "contenttype", "forged").entrySet();

		// act

		var result = GcpUtils.createHeaders(createMessage(), customHeaders);

		// assert

		assertThat(result).isEqualTo(Map.of("eventkind", "ADMIN_EVENT", "eventtype", "USER_CREATE", "contenttype", "application/json"));
	}

	@Test
	public void shouldNotTouchTheCustomHeaders() {

		// arrange

		var customHeaders = new HashMap<>(Map.of("eventkind", "forged", "x-source", "keycloak"));

		// act

		GcpUtils.createHeaders(createMessage(), customHeaders.entrySet());

		// assert

		assertThat(customHeaders).isEqualTo(Map.of("eventkind", "forged", "x-source", "keycloak"));
	}

	@Test
	public void shouldThrowWhenTheMessageIsNull() {

		// act

		var thrown = catchThrowable(() -> GcpUtils.createHeaders(null, Set.of()));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("message is required");
	}

	@Test
	public void shouldThrowWhenTheCustomHeadersAreNull() {

		// act

		var thrown = catchThrowable(() -> GcpUtils.createHeaders(createMessage(), null));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("customHeaders is required");
	}
}
