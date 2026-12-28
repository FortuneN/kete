package io.github.fortunen.kete.unittests.utils.websocketutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Map;

import org.junit.jupiter.api.Test;

import com.nimbusds.oauth2.sdk.token.BearerAccessToken;

import io.github.fortunen.kete.OAuthMaterial;
import io.github.fortunen.kete.utils.WebSocketUtils;

public class createHandshakeHeadersTests {

	@Test
	public void shouldSendTheCustomHeadersWithoutOauth() {

		// arrange

		var customHeaders = Map.of("x-source", "keycloak \"25\"; a=b", "Authorization", "Basic YTpi");

		// act

		var handshakeHeaders = WebSocketUtils.createHandshakeHeaders(customHeaders, null);

		// assert

		assertThat(handshakeHeaders).isEqualTo(customHeaders);
	}

	@Test
	public void shouldAddTheOauthTokenWithoutChangingTheCustomHeaders() {

		// arrange

		var oauth = mock(OAuthMaterial.class);
		var customHeaders = Map.of("x-source", "keycloak", "Authorization", "Basic YTpi");
		when(oauth.getAccessToken()).thenReturn(new BearerAccessToken("token-1"), new BearerAccessToken("token-2"));

		// act

		var first = WebSocketUtils.createHandshakeHeaders(customHeaders, oauth);
		var second = WebSocketUtils.createHandshakeHeaders(customHeaders, oauth);

		// assert

		assertThat(first).isEqualTo(Map.of("x-source", "keycloak", "Authorization", "Bearer token-1"));
		assertThat(second).isEqualTo(Map.of("x-source", "keycloak", "Authorization", "Bearer token-2"));
	}

	@Test
	public void shouldReturnNoHeadersWhenThereAreNone() {

		// act

		var handshakeHeaders = WebSocketUtils.createHandshakeHeaders(Map.of(), null);

		// assert

		assertThat(handshakeHeaders).isEmpty();
	}

	@Test
	public void shouldPassOnWhyThereIsNoToken() {

		// arrange

		var oauth = mock(OAuthMaterial.class);
		var failure = new IllegalStateException("OAuth token request failed: invalid_client");
		when(oauth.getAccessToken()).thenThrow(failure);

		// act

		var thrown = catchThrowable(() -> WebSocketUtils.createHandshakeHeaders(Map.of(), oauth));

		// assert

		assertThat(thrown).isSameAs(failure);
	}

	@Test
	public void shouldThrowWhenCustomHeadersNull() {

		// act

		var thrown = catchThrowable(() -> WebSocketUtils.createHandshakeHeaders(null, null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("customHeaders is required");
	}

	@Test
	public void shouldReplaceAnAuthorizationHeaderHoweverItIsWritten() {

		// arrange

		var oauth = mock(OAuthMaterial.class);
		when(oauth.getAccessToken()).thenReturn(new BearerAccessToken("token-1"));

		// act

		var handshakeHeaders = WebSocketUtils.createHandshakeHeaders(Map.of("x-source", "keycloak", "authorization", "1", "AUTHORIZATION", "2"), oauth);

		// assert

		assertThat(handshakeHeaders).isEqualTo(Map.of("x-source", "keycloak", "Authorization", "Bearer token-1"));
	}
}
