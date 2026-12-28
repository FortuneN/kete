package io.github.fortunen.kete.unittests.utils.pulsarutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

import com.nimbusds.oauth2.sdk.token.BearerAccessToken;

import io.github.fortunen.kete.OAuthMaterial;
import io.github.fortunen.kete.utils.PulsarUtils;

public class createAuthenticationTests {

	@Test
	public void shouldAskForAFreshTokenForEveryConnectionWithOAuth() throws Exception {

		// arrange

		var oauth = mock(OAuthMaterial.class);
		when(oauth.getAccessToken()).thenReturn(new BearerAccessToken("first"));

		// act

		var authentication = PulsarUtils.createAuthentication(oauth, null, null, null);
		var firstConnection = authentication.getAuthData().getCommandData();
		when(oauth.getAccessToken()).thenReturn(new BearerAccessToken("second"));
		var secondConnection = authentication.getAuthData().getCommandData();

		// assert

		assertThat(authentication.getAuthMethodName()).isEqualTo("token");
		assertThat(firstConnection).isEqualTo("first");
		assertThat(secondConnection).isEqualTo("second");
	}

	@Test
	public void shouldSendTheTokenAsItIs() throws Exception {

		for (var token : new String[] { "eyJhbGciOi.eyJzdWIi.c2ln", "file:///etc/token", "{\"token\":\"x\"}", "é \"日\"" }) {

			// act

			var authentication = PulsarUtils.createAuthentication(null, token, null, null);

			// assert

			assertThat(authentication.getAuthMethodName()).isEqualTo("token");
			assertThat(authentication.getAuthData().getCommandData()).isEqualTo(token);
		}
	}

	@Test
	public void shouldSendUsernameAndPassword() throws Exception {

		for (var password : new String[] { "secret", "", "pa\"ss\\", "é:日\n" }) {

			// act

			var authentication = PulsarUtils.createAuthentication(null, null, "do\"main\\user", password);

			// assert

			assertThat(authentication.getAuthMethodName()).isEqualTo("basic");
			assertThat(authentication.getAuthData().getCommandData()).isEqualTo("do\"main\\user:" + password);
		}
	}

	@Test
	public void shouldPreferOAuthToTokenAndTokenToPassword() throws Exception {

		// arrange

		var oauth = mock(OAuthMaterial.class);
		when(oauth.getAccessToken()).thenReturn(new BearerAccessToken("from OAuth"));

		// act

		var withEverything = PulsarUtils.createAuthentication(oauth, "configured", "user", "secret");
		var withoutOAuth = PulsarUtils.createAuthentication(null, "configured", "user", "secret");
		var withBlankToken = PulsarUtils.createAuthentication(null, " ", "user", "secret");

		// assert

		assertThat(withEverything.getAuthData().getCommandData()).isEqualTo("from OAuth");
		assertThat(withoutOAuth.getAuthData().getCommandData()).isEqualTo("configured");
		assertThat(withBlankToken.getAuthData().getCommandData()).isEqualTo("user:secret");
	}

	@Test
	public void shouldPassOnWhyThereIsNoOAuthToken() {

		// arrange

		var oauth = mock(OAuthMaterial.class);
		var failure = new IllegalStateException("the token endpoint refused the client");
		when(oauth.getAccessToken()).thenThrow(failure);

		// act

		var authentication = PulsarUtils.createAuthentication(oauth, null, null, null);
		var thrown = catchThrowable(authentication::getAuthData);

		// assert

		assertThat(thrown).rootCause().isSameAs(failure);
	}

	@Test
	public void shouldReturnNothingWithoutCredentials() {

		for (var blank : new String[] { null, "", " \t" }) {

			// act

			var authentication = PulsarUtils.createAuthentication(null, blank, blank, "secret");

			// assert

			assertThat(authentication).isNull();
		}
	}

	@Test
	public void shouldThrowWhenPasswordNull() {

		// act

		var thrown = catchThrowable(() -> PulsarUtils.createAuthentication(null, null, "user", null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("password is required");
	}
}
