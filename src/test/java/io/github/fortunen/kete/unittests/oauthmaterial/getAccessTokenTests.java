package io.github.fortunen.kete.unittests.oauthmaterial;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;

import com.nimbusds.oauth2.sdk.GrantType;
import com.nimbusds.oauth2.sdk.TokenRequest;
import com.nimbusds.oauth2.sdk.auth.ClientSecretBasic;
import com.nimbusds.oauth2.sdk.token.BearerAccessToken;
import io.github.fortunen.kete.OAuthMaterial;
import io.github.fortunen.kete.OAuthMaterial.OAuthMode;
import io.github.fortunen.kete.utils.JwtUtils;
import java.net.URI;
import java.util.HashMap;
import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class getAccessTokenTests {

	@Test
	void shouldReturnNullWhenNotEnabled() {

		// arrange

		var oauth = OAuthMaterial.builder()
			.withEnabled(false)
			.build();

		// act

		var result = oauth.getAccessToken();

		// assert

		assertThat(result)
			.as("Should return null when OAuth is not enabled")
			.isNull();
	}

	@Test
	void shouldReturnNullWhenDisabledViaConfiguration() {

		// arrange

		var oauth = OAuthMaterial.builder()
			.withEnabled(false)
			.withMode(OAuthMode.EXTERNAL)
			.withTokenUri(URI.create("http://localhost/token"))
			.withClientId("test-client")
			.withClientSecret("test-secret")
			.build();

		// act

		var result = oauth.getAccessToken();

		// assert

		assertThat(result)
			.as("Should return null when OAuth is disabled even with full configuration")
			.isNull();
	}

	@Test
	void shouldRequestTokenWithClientCredentials() {

		// arrange

		var map = createConfigurationMap();
		map.put("scope", "events:write events:read");
		map.put("timeout-seconds", "12");
		var oauth = OAuthMaterial.builder()
			.withConfiguration(new MapConfiguration(map))
			.build();
		var token = new BearerAccessToken("token-value");
		var tokenRequest = ArgumentCaptor.forClass(TokenRequest.class);

		try (var jwtUtils = mockStatic(JwtUtils.class)) {

			jwtUtils.when(() -> JwtUtils.exchange(any(TokenRequest.class), eq(12))).thenReturn(token);

			// act

			var result = oauth.getAccessToken();

			// assert

			assertThat(result).isSameAs(token);
			jwtUtils.verify(() -> JwtUtils.exchange(tokenRequest.capture(), eq(12)));
		}

		var request = tokenRequest.getValue();
		var clientAuthentication = (ClientSecretBasic) request.getClientAuthentication();
		assertThat(request.getEndpointURI()).isEqualTo(URI.create("https://auth.example.com/token"));
		assertThat(request.getAuthorizationGrant().getType()).isEqualTo(GrantType.CLIENT_CREDENTIALS);
		assertThat(clientAuthentication.getClientID().getValue()).isEqualTo("test-client");
		assertThat(clientAuthentication.getClientSecret().getValue()).isEqualTo("test-secret");
		assertThat(request.getScope().toStringList()).containsExactly("events:write", "events:read");
	}

	@Test
	void shouldRequestTokenWithoutScopeWhenNoneIsConfigured() {

		// arrange

		var oauth = OAuthMaterial.builder()
			.withConfiguration(new MapConfiguration(createConfigurationMap()))
			.build();
		var token = new BearerAccessToken("token-value");
		var tokenRequest = ArgumentCaptor.forClass(TokenRequest.class);

		try (var jwtUtils = mockStatic(JwtUtils.class)) {

			jwtUtils.when(() -> JwtUtils.exchange(any(TokenRequest.class), eq(30))).thenReturn(token);

			// act

			var result = oauth.getAccessToken();

			// assert

			assertThat(result).isSameAs(token);
			jwtUtils.verify(() -> JwtUtils.exchange(tokenRequest.capture(), eq(30)));
		}

		assertThat(tokenRequest.getValue().getScope()).isNull();
	}

	private static HashMap<String, Object> createConfigurationMap() {

		var map = new HashMap<String, Object>();
		map.put("enabled", "true");
		map.put("mode", "external");
		map.put("token-url", "https://auth.example.com/token");
		map.put("client-id", "test-client");
		map.put("client-secret", "test-secret");

		return map;
	}
}
