package io.github.fortunen.kete.unittests.oauthmaterial;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mockStatic;

import com.nimbusds.oauth2.sdk.token.BearerAccessToken;
import io.github.fortunen.kete.OAuthMaterial;
import io.github.fortunen.kete.OAuthMaterial.OAuthMode;
import io.github.fortunen.kete.utils.JwtUtils;
import java.io.IOException;
import java.net.URI;
import org.junit.jupiter.api.Test;

class isTokenRequestFailingTests {

	@Test
	void shouldBeFailingFromTheRefusalUntilATokenArrives() {

		// arrange

		var oauth = OAuthMaterial.builder()
			.withEnabled(true)
			.withMode(OAuthMode.EXTERNAL)
			.withTokenUri(URI.create("http://localhost/token"))
			.withClientId("test-client")
			.withClientSecret("test-secret")
			.build();

		try (var jwtUtils = mockStatic(JwtUtils.class)) {

			jwtUtils.when(() -> JwtUtils.exchange(any(), anyInt()))
				.thenAnswer(invocation -> { throw new IOException("OAuth token request failed: invalid_client"); })
				.thenReturn(new BearerAccessToken("token-value"));

			// act

			var failingAtFirst = oauth.isTokenRequestFailing();
			var thrown = catchThrowable(oauth::getAccessToken);
			var failingAfterRefusal = oauth.isTokenRequestFailing();
			oauth.getAccessToken();
			var failingAfterToken = oauth.isTokenRequestFailing();

			// assert

			assertThat(thrown).isInstanceOf(IOException.class).hasMessage("OAuth token request failed: invalid_client");
			assertThat(failingAtFirst).isFalse();
			assertThat(failingAfterRefusal).isTrue();
			assertThat(failingAfterToken).isFalse();
		}
	}
}
