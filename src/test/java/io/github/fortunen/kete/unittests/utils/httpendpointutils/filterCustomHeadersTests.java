package io.github.fortunen.kete.unittests.utils.httpendpointutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.HeaderUtils;
import io.github.fortunen.kete.utils.HttpEndpointUtils.Authentication;
import io.github.fortunen.kete.utils.HttpEndpointUtils;

public class filterCustomHeadersTests {

	private static final Authentication NO_AUTHENTICATION = new Authentication(null, null, null, false);

	@Test
	public void shouldDropEachHeaderThatTheDestinationSetsItself() {

		for (var name : new String[] { "Content-Type", "content-type", "CONTENT-TYPE", "x-eventkind", "X-EventKind", "X-EVENTKIND", "x-eventtype", "X-EventType", "X-EVENTTYPE" }) {

			// arrange

			var customHeaders = Set.of(Map.entry(name, "mine"), Map.entry("X-Custom", "keep"));

			// act

			var filtered = HttpEndpointUtils.filterCustomHeaders(customHeaders, NO_AUTHENTICATION);

			// assert

			assertThat(filtered).as(name).containsExactly(Map.entry("X-Custom", "keep"));
		}
	}

	@Test
	public void shouldKeepHeadersWithSimilarNames() {

		// arrange

		var customHeaders = Set.of(Map.entry("Content-Type-2", "1"), Map.entry("eventkind", "2"), Map.entry("eventtype", "3"), Map.entry("x-eventtypes", "4"), Map.entry("Content-Encoding", "5"), Map.entry("Authorization", "6"));

		// act

		var filtered = HttpEndpointUtils.filterCustomHeaders(customHeaders, NO_AUTHENTICATION);

		// assert

		assertThat(filtered).isEqualTo(customHeaders);
	}

	@Test
	public void shouldNotChangeTheGivenHeaders() {

		// arrange

		var customHeaders = new LinkedHashSet<>(List.of(Map.entry("Content-Type", "text/plain"), Map.entry("X-Custom", "keep")));

		// act

		HttpEndpointUtils.filterCustomHeaders(customHeaders, NO_AUTHENTICATION);

		// assert

		assertThat(customHeaders).containsExactly(Map.entry("Content-Type", "text/plain"), Map.entry("X-Custom", "keep"));
	}

	@Test
	public void shouldReturnNothingWithoutCustomHeaders() {

		// act

		var filtered = HttpEndpointUtils.filterCustomHeaders(Set.of(), NO_AUTHENTICATION);

		// assert

		assertThat(filtered).isEmpty();
	}

	@Test
	public void shouldThrowWhenCustomHeadersNull() {

		// act

		var thrown = catchThrowable(() -> HttpEndpointUtils.filterCustomHeaders(null, NO_AUTHENTICATION));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("customHeaders is required");
	}

	// a server would otherwise see two values and choose one

	@Test
	public void shouldDropTheHeaderOfTheAuthentication() {

		// arrange

		var basic = new Authentication("Authorization", "Basic YTpi", null, false);
		var oauth = new Authentication(null, null, null, true);
		var apiKey = new Authentication("X-API-Key", "secret", null, false);

		for (var name : new String[] { "Authorization", "authorization", "AUTHORIZATION" }) {

			var customHeaders = Set.of(Map.entry(name, "mine"), Map.entry("X-Custom", "keep"));

			// act & assert

			assertThat(HttpEndpointUtils.filterCustomHeaders(customHeaders, basic)).as(name).containsExactly(Map.entry("X-Custom", "keep"));
			assertThat(HttpEndpointUtils.filterCustomHeaders(customHeaders, oauth)).as(name).containsExactly(Map.entry("X-Custom", "keep"));
			assertThat(HttpEndpointUtils.filterCustomHeaders(customHeaders, apiKey)).as(name).isEqualTo(customHeaders);
			assertThat(HttpEndpointUtils.filterCustomHeaders(customHeaders, NO_AUTHENTICATION)).as(name).isEqualTo(customHeaders);
		}

		assertThat(HttpEndpointUtils.filterCustomHeaders(Set.of(Map.entry("x-api-KEY", "mine")), apiKey)).isEmpty();
	}

	// the value may be a secret, so the message must not contain it

	@Test
	public void shouldNameTheHeaderThatHttpDoesNotAllow() {

		for (var customHeader : List.of(Map.entry("X Y", "secret"), Map.entry("X-\u00DF", "secret"), Map.entry("X:Y", "secret"), Map.entry("X-Y", "secret\r\nX-Forged: 1"), Map.entry("X-Y", "secret\n"), Map.entry("Host", "secret"), Map.entry("content-length", "secret"), Map.entry("Connection", "secret"))) {

			// act

			var thrown = catchThrowable(() -> HttpEndpointUtils.filterCustomHeaders(Set.of(customHeader), NO_AUTHENTICATION));

			// assert

			assertThat(thrown).as(customHeader.toString()).isInstanceOf(IllegalStateException.class).hasNoCause()
				.hasMessage("the header '" + customHeader.getKey() + "' cannot be sent: it has characters that HTTP does not allow, or a name that only the HTTP client may set");
		}
	}

	// they arrive as question marks, which KETE only warns about

	@Test
	public void shouldKeepValuesOutsideAscii() {

		// arrange

		var customHeaders = Set.of(Map.entry("X-City", "K\u00F6ln"));

		// act

		var filtered = HttpEndpointUtils.filterCustomHeaders(customHeaders, NO_AUTHENTICATION);

		// assert

		assertThat(filtered).isEqualTo(customHeaders);
	}

	@Test
	public void shouldThrowWhenAuthenticationNull() {

		// act

		var thrown = catchThrowable(() -> HttpEndpointUtils.filterCustomHeaders(Set.of(), null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("authentication is required");
	}

	@Test
	public void shouldWarnAboutLostCharactersOnlyInHeadersThatAreSent() {

		// arrange

		try (var warnings = mockStatic(HeaderUtils.class)) {

			// act

			HttpEndpointUtils.filterCustomHeaders(Set.of(Map.entry("X-City", "K\u00F6ln"), Map.entry("Content-Type", "\u00F6")), NO_AUTHENTICATION);

			// assert

			warnings.verify(() -> HeaderUtils.warnAboutLostCharacters(eq(Set.of(Map.entry("X-City", "K\u00F6ln"))), any()));
		}
	}
}
