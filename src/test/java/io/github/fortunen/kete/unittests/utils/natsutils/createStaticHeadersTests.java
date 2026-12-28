package io.github.fortunen.kete.unittests.utils.natsutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.NatsUtils;

public class createStaticHeadersTests {

	@Test
	public void shouldContainTheCustomHeaders() {

		// act

		var headers = NatsUtils.createStaticHeaders(Map.of("X-Source", "keycloak", "x-source", "2", "X-Text", "\"a\":\t${realm} \\", "X-Empty", "").entrySet());

		// assert

		assertThat(headers.toMap()).isEqualTo(Map.of("X-Source", List.of("keycloak"), "x-source", List.of("2"), "X-Text", List.of("\"a\":\t${realm} \\"), "X-Empty", List.of("")));
	}

	@Test
	public void shouldBeEmptyWithoutCustomHeaders() {

		// act

		var headers = NatsUtils.createStaticHeaders(Set.of());

		// assert

		assertThat(headers.toMap()).isEmpty();
	}

	// a line break would end the header and start another one, or the body

	@Test
	public void shouldNameTheHeaderThatNatsDoesNotAllow() {

		for (var customHeader : List.of(Map.entry("X-Source", "a\r\nX-Forged: b"), Map.entry("X-Source", "a\nb"), Map.entry("X-Source", "K\u00F6ln"), Map.entry("X-Source\r\nX-Forged", "a"), Map.entry("X Source", "a"), Map.entry("X:Source", "a"), Map.entry("X-\u00DF", "a"))) {

			// act

			var thrown = catchThrowable(() -> NatsUtils.createStaticHeaders(Set.of(customHeader)));

			// assert

			assertThat(thrown).as(customHeader.toString()).isInstanceOf(IllegalStateException.class).hasMessageStartingWith("the header '" + customHeader.getKey() + "' cannot be sent: ").hasMessageContaining("invalid character").hasCauseInstanceOf(IllegalArgumentException.class);
		}
	}

	@Test
	public void shouldThrowWhenCustomHeadersNull() {

		// act

		var thrown = catchThrowable(() -> NatsUtils.createStaticHeaders(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("customHeaders is required");
	}
}
