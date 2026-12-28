package io.github.fortunen.kete.unittests.utils.socketioutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.nimbusds.oauth2.sdk.token.BearerAccessToken;

import io.github.fortunen.kete.OAuthMaterial;
import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.testutils.FakeSocketioServer;
import io.github.fortunen.kete.utils.SocketIOUtils;
import io.socket.client.IO;

public class addAuthorizationTests {

	private static OAuthMaterial createOauth(String... tokens) {

		var oauth = mock(OAuthMaterial.class);
		var stubbing = when(oauth.getAccessToken());

		for (var token : tokens) {
			stubbing = stubbing.thenReturn(new BearerAccessToken(token));
		}

		return oauth;
	}

	@Test
	public void shouldAddTheTokenWhenThereAreNoHeaders() {

		// arrange

		var options = new IO.Options();

		// act

		SocketIOUtils.addAuthorization(options, createOauth("token-1"));

		// assert

		assertThat(options.extraHeaders).isEqualTo(Map.of("Authorization", List.of("Bearer token-1")));
	}

	@Test
	public void shouldKeepTheOtherHeadersAndReplaceTheOldToken() {

		// arrange

		var oauth = createOauth("token-1", "token-2");
		var options = SocketIOUtils.createOptions(null, 5, Map.of("x-source", "keycloak", "Authorization", "Basic YTpi"), TlsMaterial.builder().build());

		// act

		SocketIOUtils.addAuthorization(options, oauth);
		SocketIOUtils.addAuthorization(options, oauth);

		// assert

		assertThat(options.extraHeaders).isEqualTo(Map.of("x-source", List.of("keycloak"), "Authorization", List.of("Bearer token-2")));
	}

	@Test
	public void shouldSendTheTokenToTheServer() throws Exception {

		// arrange

		var options = new IO.Options();

		try (var server = new FakeSocketioServer()) {

			// act

			SocketIOUtils.addAuthorization(options, createOauth("token-1"));

			// assert

			var socket = IO.socket(URI.create(server.getUrl()), options);
			SocketIOUtils.connect(socket, 5);
			assertThat(server.takeHandshake().headers().get("Authorization")).containsExactly("Bearer token-1");
			socket.close();
		}
	}

	@Test
	public void shouldPassOnWhyThereIsNoToken() {

		// arrange

		var oauth = mock(OAuthMaterial.class);
		var failure = new IllegalStateException("OAuth token request failed: invalid_client");
		when(oauth.getAccessToken()).thenThrow(failure);

		// act

		var thrown = catchThrowable(() -> SocketIOUtils.addAuthorization(new IO.Options(), oauth));

		// assert

		assertThat(thrown).isSameAs(failure);
	}

	@Test
	public void shouldThrowWhenOptionsNull() {

		// act

		var thrown = catchThrowable(() -> SocketIOUtils.addAuthorization(null, createOauth("token-1")));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("options is required");
	}

	@Test
	public void shouldThrowWhenOauthNull() {

		// act

		var thrown = catchThrowable(() -> SocketIOUtils.addAuthorization(new IO.Options(), null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("oauth is required");
	}

	@Test
	public void shouldReplaceAnAuthorizationHeaderHoweverItIsWritten() {

		// arrange

		var options = SocketIOUtils.createOptions(null, 5, Map.of("x-source", "keycloak", "authorization", "1", "AUTHORIZATION", "2"), TlsMaterial.builder().build());

		// act

		SocketIOUtils.addAuthorization(options, createOauth("token-1"));

		// assert

		assertThat(options.extraHeaders).isEqualTo(Map.of("x-source", List.of("keycloak"), "Authorization", List.of("Bearer token-1")));
	}
}
