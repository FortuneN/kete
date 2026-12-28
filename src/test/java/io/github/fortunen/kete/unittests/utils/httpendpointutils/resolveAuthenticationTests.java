package io.github.fortunen.kete.unittests.utils.httpendpointutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.net.URI;
import java.util.HashMap;
import java.util.Map;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.Test;
import org.keycloak.models.KeycloakSession;

import io.github.fortunen.kete.utils.HttpEndpointUtils;

public class resolveAuthenticationTests {

	private static final HttpEndpointUtils.Authentication NO_AUTHENTICATION = new HttpEndpointUtils.Authentication(null, null, null, false);

	private static MapConfiguration configuration(Map<String, Object> values) {
		return new MapConfiguration(new HashMap<>(values));
	}

	private static HttpEndpointUtils.Authentication resolve(String authenticationType, Map<String, Object> values) {
		return HttpEndpointUtils.resolveAuthentication(configuration(values), authenticationType, null, null);
	}

	@Test
	public void shouldUseNoAuthenticationWithoutAuthenticationType() {

		for (var authenticationType : new String[] { null, "", "  " }) {

			// act

			var authentication = resolve(authenticationType, Map.of("basic-username", "alice", "basic-password", "secret", "oauth.enabled", true));

			// assert

			assertThat(authentication).isEqualTo(NO_AUTHENTICATION);
		}
	}

	@Test
	public void shouldEncodeUserNameAndPasswordAsUtf8() {

		// act

		var authentication = resolve("basic", Map.of("basic-username", " j\u00F6rg ", "basic-password", " p:\u20AC "));

		// assert - the base64 of user name, colon and password in UTF-8, without the spaces around the values

		assertThat(authentication).isEqualTo(new HttpEndpointUtils.Authentication("Authorization", "Basic asO2cmc6cDrigqw=", null, false));
	}

	@Test
	public void shouldRequireTheUserNameForBasic() {

		// act

		var missing = catchThrowable(() -> resolve("basic", Map.of("basic-password", "secret")));
		var blank = catchThrowable(() -> resolve("basic", Map.of("basic-username", " ", "basic-password", "secret")));

		// assert

		assertThat(missing).isInstanceOf(IllegalStateException.class).hasMessage("basic-username is required when authentication-type is 'basic'");
		assertThat(blank).isInstanceOf(IllegalStateException.class).hasMessage("basic-username is required when authentication-type is 'basic'");
	}

	@Test
	public void shouldRequireThePasswordForBasic() {

		// act

		var missing = catchThrowable(() -> resolve("basic", Map.of("basic-username", "alice")));
		var blank = catchThrowable(() -> resolve("basic", Map.of("basic-username", "alice", "basic-password", " ")));

		// assert

		assertThat(missing).isInstanceOf(IllegalStateException.class).hasMessage("basic-password is required when authentication-type is 'basic'");
		assertThat(blank).isInstanceOf(IllegalStateException.class).hasMessage("basic-password is required when authentication-type is 'basic'");
	}

	@Test
	public void shouldSendTheApiKey() {

		// act

		var authentication = resolve("api-key", Map.of("api-key-value", " key-1 ", "x-api-key-value", "key-2"));

		// assert

		assertThat(authentication).isEqualTo(new HttpEndpointUtils.Authentication("Api-Key", "key-1", null, false));
	}

	@Test
	public void shouldRequireTheValueForApiKey() {

		// act

		var missing = catchThrowable(() -> resolve("api-key", Map.of("x-api-key-value", "key-2")));
		var blank = catchThrowable(() -> resolve("api-key", Map.of("api-key-value", " ")));

		// assert

		assertThat(missing).isInstanceOf(IllegalStateException.class).hasMessage("api-key-value is required when authentication-type is 'api-key'");
		assertThat(blank).isInstanceOf(IllegalStateException.class).hasMessage("api-key-value is required when authentication-type is 'api-key'");
	}

	@Test
	public void shouldSendTheXApiKey() {

		// act

		var authentication = resolve("x-api-key", Map.of("api-key-value", "key-1", "x-api-key-value", " key-2 "));

		// assert

		assertThat(authentication).isEqualTo(new HttpEndpointUtils.Authentication("X-API-Key", "key-2", null, false));
	}

	@Test
	public void shouldRequireTheValueForXApiKey() {

		// act

		var missing = catchThrowable(() -> resolve("x-api-key", Map.of("api-key-value", "key-1")));
		var blank = catchThrowable(() -> resolve("x-api-key", Map.of("x-api-key-value", " ")));

		// assert

		assertThat(missing).isInstanceOf(IllegalStateException.class).hasMessage("x-api-key-value is required when authentication-type is 'x-api-key'");
		assertThat(blank).isInstanceOf(IllegalStateException.class).hasMessage("x-api-key-value is required when authentication-type is 'x-api-key'");
	}

	@Test
	public void shouldUseTheOauthSettings() {

		// act

		var authentication = resolve("oauth", Map.of("oauth.enabled", true, "oauth.token-url", "http://token.example/token", "oauth.client-id", "client-1", "oauth.client-secret", "secret"));

		// assert

		assertThat(authentication.oauthEnabled()).isTrue();
		assertThat(authentication.headerName()).isNull();
		assertThat(authentication.headerValue()).isNull();
		assertThat(authentication.oauth().getTokenUri()).isEqualTo(URI.create("http://token.example/token"));
		assertThat(authentication.oauth().getClientId().getValue()).isEqualTo("client-1");
		assertThat(authentication.oauth().getClientSecret().getValue()).isEqualTo("secret");
	}

	@Test
	public void shouldNotTurnOauthOnByItself() {

		// act

		var authentication = resolve("oauth", Map.of("oauth.token-url", "http://token.example/token"));

		// assert

		assertThat(authentication.oauthEnabled()).isFalse();
		assertThat(authentication.oauth().isEnabled()).isFalse();
		assertThat(authentication.headerName()).isNull();
		assertThat(authentication.headerValue()).isNull();
	}

	@Test
	public void shouldRegisterTheInternalOauthClientInTheRealmOfTheRoute() {

		// arrange

		var keycloakSession = mock(KeycloakSession.class);

		// act

		var authentication = HttpEndpointUtils.resolveAuthentication(configuration(Map.of("oauth.enabled", true, "oauth.mode", "internal")), "oauth", "my-realm", keycloakSession);

		// assert

		assertThat(authentication.oauthEnabled()).isTrue();
		assertThat(authentication.oauth().getRealm()).isEqualTo("my-realm");
		verify(keycloakSession, atLeastOnce()).getKeycloakSessionFactory();
	}

	@Test
	public void shouldRejectAnyOtherAuthenticationType() {

		for (var authenticationType : new String[] { "bearer", "Basic", " basic", "${realmLowerCase}" }) {

			// act

			var thrown = catchThrowable(() -> resolve(authenticationType, Map.of()));

			// assert

			assertThat(thrown).as(authenticationType).isInstanceOf(IllegalStateException.class).hasMessage("authentication-type must be one of: oauth, basic, api-key, x-api-key");
		}
	}

	@Test
	public void shouldThrowWhenConfigurationNull() {

		// act

		var thrown = catchThrowable(() -> HttpEndpointUtils.resolveAuthentication(null, null, null, null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("configuration is required");
	}
}
