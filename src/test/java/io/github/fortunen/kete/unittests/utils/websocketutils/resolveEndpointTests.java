package io.github.fortunen.kete.unittests.utils.websocketutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;

import java.net.URI;
import java.util.HashMap;
import java.util.Map;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.utils.HeaderUtils;
import io.github.fortunen.kete.utils.WebSocketUtils;

public class resolveEndpointTests {

	private static MapConfiguration configuration(Map<String, Object> values) {
		return new MapConfiguration(new HashMap<>(values));
	}

	private static TlsMaterial tls(boolean enabled) {
		return TlsMaterial.builder().withEnabled(enabled).build();
	}

	private static Throwable resolveAndFail(Map<String, Object> values) {
		return catchThrowable(() -> WebSocketUtils.resolveEndpoint(configuration(values), tls(false)));
	}

	@Test
	public void shouldTakeEverythingFromAWsUrl() {

		// arrange

		var tls = tls(false);

		// act

		var endpoint = WebSocketUtils.resolveEndpoint(configuration(Map.of("url", " ws://hub.example:8080/a%20b?x=%26 ", "host", "other.example", "port", 1, "path", "/other")), tls);

		// assert

		assertThat(endpoint).isEqualTo(new WebSocketUtils.Endpoint("ws://hub.example:8080/a%20b?x=%26", "ws", "hub.example", 8080, null, tls));
		assertThat(endpoint.tls()).isSameAs(tls);
	}

	@Test
	public void shouldUseTheDefaultPortWhenTheUrlHasNoUsablePort() {

		// act

		var ws = WebSocketUtils.resolveEndpoint(configuration(Map.of("url", "ws://hub.example")), tls(false));
		var wss = WebSocketUtils.resolveEndpoint(configuration(Map.of("url", "wss://hub.example")), tls(true));
		var wsWithPortZero = WebSocketUtils.resolveEndpoint(configuration(Map.of("url", "ws://hub.example:0")), tls(false));
		var wssWithPortZero = WebSocketUtils.resolveEndpoint(configuration(Map.of("url", "wss://hub.example:0")), tls(true));

		// assert

		assertThat(ws.port()).isEqualTo(80);
		assertThat(wss.port()).isEqualTo(443);
		assertThat(wsWithPortZero.port()).isEqualTo(80);
		assertThat(wssWithPortZero.port()).isEqualTo(443);
	}

	@Test
	public void shouldTakeTheLowestPortFromTheUrl() {

		// act

		var ws = WebSocketUtils.resolveEndpoint(configuration(Map.of("url", "ws://hub.example:1/events")), tls(false));
		var wss = WebSocketUtils.resolveEndpoint(configuration(Map.of("url", "wss://hub.example:1/events")), tls(true));

		// assert

		assertThat(ws.port()).isEqualTo(1);
		assertThat(wss.port()).isEqualTo(1);
	}

	@Test
	public void shouldTurnTlsOnForAWssUrlWithTheOtherTlsSettings() {

		// arrange

		var configuration = configuration(Map.of("url", "wss://hub.example/events", "tls.enabled", false, "tls.verify-hostname", true));

		// act

		var endpoint = WebSocketUtils.resolveEndpoint(configuration, tls(false));

		// assert

		assertThat(endpoint.url()).isEqualTo("wss://hub.example/events");
		assertThat(endpoint.scheme()).isEqualTo("wss");
		assertThat(endpoint.host()).isEqualTo("hub.example");
		assertThat(endpoint.path()).isNull();
		assertThat(endpoint.tls().isEnabled()).isTrue();
		assertThat(endpoint.tls().isVerifyHostname()).isTrue();
		assertThat(endpoint.tls().getKeyStoreAndTrustStoreSSLContext()).isNotNull();
		assertThat(configuration.getBoolean("tls.enabled")).isFalse();
	}

	@Test
	public void shouldKeepTheTlsMaterialWhenTlsIsAlreadyOn() {

		// arrange

		var tls = tls(true);

		// act

		var endpoint = WebSocketUtils.resolveEndpoint(configuration(Map.of("url", "wss://hub.example/events")), tls);

		// assert

		assertThat(endpoint.tls()).isSameAs(tls);
	}

	@Test
	public void shouldKeepThePlaceholdersOfTheUrl() {

		// act

		var endpoint = WebSocketUtils.resolveEndpoint(configuration(Map.of("url", "ws://${realmLowerCase}.example/events/${eventTypeKebabCase}?kind=${kindLowerCase}")), tls(false));

		// assert

		assertThat(endpoint.url()).isEqualTo("ws://${realmLowerCase}.example/events/${eventTypeKebabCase}?kind=${kindLowerCase}");
		assertThat(endpoint.port()).isEqualTo(80);
	}

	@Test
	public void shouldTakeEverythingFromTheSettingsWithoutUrl() {

		// arrange

		var tls = tls(false);

		// act

		var endpoint = WebSocketUtils.resolveEndpoint(configuration(Map.of("url", " ", "host", " hub.example ", "port", 8080, "path", " /events?x=1 ")), tls);

		// assert

		assertThat(endpoint).isEqualTo(new WebSocketUtils.Endpoint("ws://hub.example:8080/events?x=1", "ws", "hub.example", 8080, "/events?x=1", tls));
		assertThat(endpoint.tls()).isSameAs(tls);
	}

	@Test
	public void shouldUseTheDefaultsWithoutUrlPortAndPath() {

		// arrange

		var tlsOn = tls(true);
		var tlsOff = tls(false);

		// act

		var plain = WebSocketUtils.resolveEndpoint(configuration(Map.of("host", "hub.example")), tlsOff);
		var secure = WebSocketUtils.resolveEndpoint(configuration(Map.of("host", "hub.example")), tlsOn);

		// assert

		assertThat(plain).isEqualTo(new WebSocketUtils.Endpoint("ws://hub.example:80/", "ws", "hub.example", 80, "/", tlsOff));
		assertThat(secure).isEqualTo(new WebSocketUtils.Endpoint("wss://hub.example:443/", "wss", "hub.example", 443, "/", tlsOn));
	}

	@Test
	public void shouldStartThePathWithASlash() {

		// act

		var relative = WebSocketUtils.resolveEndpoint(configuration(Map.of("host", "hub.example", "path", "${realmLowerCase}/events")), tls(false));
		var blank = WebSocketUtils.resolveEndpoint(configuration(Map.of("host", "hub.example", "path", " ")), tls(false));

		// assert

		assertThat(relative.path()).isEqualTo("/${realmLowerCase}/events");
		assertThat(relative.url()).isEqualTo("ws://hub.example:80/${realmLowerCase}/events");
		assertThat(blank.path()).isEqualTo("/");
		assertThat(blank.url()).isEqualTo("ws://hub.example:80/");
	}

	@Test
	public void shouldAcceptTheLowestAndTheHighestPort() {

		// act

		var lowest = WebSocketUtils.resolveEndpoint(configuration(Map.of("host", "hub.example", "port", 1)), tls(false));
		var highest = WebSocketUtils.resolveEndpoint(configuration(Map.of("host", "hub.example", "port", "65535")), tls(false));

		// assert

		assertThat(lowest.port()).isEqualTo(1);
		assertThat(highest.port()).isEqualTo(65535);
	}

	@Test
	public void shouldRejectAnImpossiblePort() {

		for (var port : new int[] { -1, 0, 65536 }) {

			// act

			var thrown = resolveAndFail(Map.of("host", "hub.example", "port", port));

			// assert

			assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("port must be between 1 and 65535");
		}
	}

	@Test
	public void shouldRequireAHost() {

		// act

		var missing = resolveAndFail(Map.of("port", 8080));
		var blank = resolveAndFail(Map.of("host", " "));
		var missingInUrl = resolveAndFail(Map.of("url", "ws:///events"));
		var withoutScheme = resolveAndFail(Map.of("url", "hub.example/events"));

		// assert

		assertThat(missing).isInstanceOf(IllegalStateException.class).hasMessage("host is required");
		assertThat(blank).isInstanceOf(IllegalStateException.class).hasMessage("host is required");
		assertThat(missingInUrl).isInstanceOf(IllegalStateException.class).hasMessage("url must contain a valid host");
		assertThat(withoutScheme).isInstanceOf(IllegalStateException.class).hasMessage("url must contain a valid host");
	}

	@Test
	public void shouldRejectAnyOtherScheme() {

		for (var url : new String[] { "http://hub.example/events", "https://hub.example/events", "wsx://hub.example/events" }) {

			// act

			var thrown = resolveAndFail(Map.of("url", url));

			// assert

			assertThat(thrown).as(url).isInstanceOf(IllegalStateException.class).hasMessage("url must start with 'ws://' or 'wss://'");
		}
	}

	@Test
	public void shouldRejectAUrlThatCannotBeRead() {

		// act

		var thrown = resolveAndFail(Map.of("url", "ws://hub.example/a b"));

		// assert

		assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	public void shouldThrowWhenConfigurationNull() {

		// act

		var thrown = catchThrowable(() -> WebSocketUtils.resolveEndpoint(null, tls(false)));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("configuration is required");
	}

	@Test
	public void shouldThrowWhenTlsNull() {

		// act

		var thrown = catchThrowable(() -> WebSocketUtils.resolveEndpoint(configuration(Map.of("url", "ws://hub.example")), null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("tls is required");
	}

	@Test
	public void shouldWarnAboutCredentialsInTheUrl() {

		// arrange

		try (var warnings = mockStatic(HeaderUtils.class)) {

			// act

			WebSocketUtils.resolveEndpoint(new MapConfiguration(new HashMap<>(Map.of("url", "ws://alice:secret@hub.example/events"))), TlsMaterial.builder().build());

			// assert

			warnings.verify(() -> HeaderUtils.warnAboutCredentialsInUrl(eq(URI.create("ws://alice:secret@hub.example/events")), eq("headers.Authorization"), any()));
		}
	}
}
