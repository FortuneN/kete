package io.github.fortunen.kete.unittests.utils.signalrutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.UnaryOperator;

import javax.net.ssl.SSLContext;

import org.java_websocket.drafts.Draft_6455;
import org.junit.jupiter.api.Test;

import com.microsoft.signalr.HttpHubConnectionBuilder;
import com.microsoft.signalr.HubConnection;
import com.microsoft.signalr.HubConnectionBuilder;
import com.microsoft.signalr.HubConnectionState;
import com.microsoft.signalr.TransportEnum;
import com.nimbusds.oauth2.sdk.token.BearerAccessToken;

import io.github.fortunen.kete.OAuthMaterial;
import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.testutils.RecordingWebSocketServer;
import io.github.fortunen.kete.utils.SignalRUtils;

public class createConnectionBuilderTests {

	private static final String END_OF_MESSAGE = "\u001E";
	private static final TlsMaterial NO_TLS = TlsMaterial.builder().build();
	private static final UnaryOperator<String> HUB = message -> message.contains("\"protocol\"") ? "{}" + END_OF_MESSAGE : null;

	private static RecordingWebSocketServer createHub(SSLContext sslContext) {
		return new RecordingWebSocketServer(HUB, sslContext, new Draft_6455());
	}

	// a hub that is asked for its transports first would need an HTTP server as well

	private static HubConnection build(HttpHubConnectionBuilder connectionBuilder) {
		return connectionBuilder.withTransport(TransportEnum.WEBSOCKETS).shouldSkipNegotiate(true).build();
	}

	private static void start(HubConnection hubConnection) {
		assertThat(hubConnection.start().blockingAwait(5, TimeUnit.SECONDS)).isTrue();
	}

	private static void stop(HubConnection hubConnection) {
		assertThat(hubConnection.stop().blockingAwait(5, TimeUnit.SECONDS)).isTrue();
	}

	@Test
	public void shouldConnectToTheHubWithTheCustomHeaders() throws Exception {

		// arrange

		try (var hub = createHub(null)) {

			var customHeaders = Map.of("x-source", "keycloak \"25\"; a=b", "X-Other", "2");

			// act

			var hubConnection = build(SignalRUtils.createConnectionBuilder("http://127.0.0.1:" + hub.getPort() + "/events/hub?x=1", customHeaders, null, null, 5, NO_TLS));

			// assert

			start(hubConnection);
			var handshake = hub.takeHandshake();
			assertThat(hubConnection.getConnectionState()).isEqualTo(HubConnectionState.CONNECTED);
			assertThat(handshake.path()).isEqualTo("/events/hub?x=1");
			assertThat(handshake.headers()).containsEntry("x-source", "keycloak \"25\"; a=b").containsEntry("X-Other", "2").doesNotContainKey("Authorization");
			stop(hubConnection);
		}
	}

	@Test
	public void shouldSendTheAccessToken() throws Exception {

		// arrange

		try (var hub = createHub(null)) {

			// act

			var hubConnection = build(SignalRUtils.createConnectionBuilder("http://127.0.0.1:" + hub.getPort(), Map.of(), null, "token-1", 5, NO_TLS));

			// assert

			start(hubConnection);
			assertThat(hub.takeHandshake().headers()).containsEntry("Authorization", "Bearer token-1");
			stop(hubConnection);
		}
	}

	@Test
	public void shouldSendNoTokenWhenTheAccessTokenIsBlank() throws Exception {

		// arrange

		try (var hub = createHub(null)) {

			for (var accessToken : new String[] { null, "", "  " }) {

				// act

				var hubConnection = build(SignalRUtils.createConnectionBuilder("http://127.0.0.1:" + hub.getPort(), Map.of(), null, accessToken, 5, NO_TLS));

				// assert

				start(hubConnection);
				assertThat(hub.takeHandshake().headers()).doesNotContainKey("Authorization");
				stop(hubConnection);
			}
		}
	}

	@Test
	public void shouldAskForTheCurrentOauthTokenForEachConnectionAndIgnoreTheAccessToken() throws Exception {

		// arrange

		var oauth = mock(OAuthMaterial.class);
		when(oauth.getAccessToken()).thenReturn(new BearerAccessToken("oauth-1"), new BearerAccessToken("oauth-2"));

		try (var hub = createHub(null)) {

			// act

			var hubConnection = build(SignalRUtils.createConnectionBuilder("http://127.0.0.1:" + hub.getPort(), Map.of(), oauth, "token-1", 5, NO_TLS));

			// assert

			start(hubConnection);
			assertThat(hub.takeHandshake().headers()).containsEntry("Authorization", "Bearer oauth-1");
			stop(hubConnection);
			start(hubConnection);
			assertThat(hub.takeHandshake().headers()).containsEntry("Authorization", "Bearer oauth-2");
			stop(hubConnection);
		}
	}

	@Test
	public void shouldPassOnWhyThereIsNoOauthToken() {

		// arrange

		var oauth = mock(OAuthMaterial.class);
		var failure = new IllegalStateException("OAuth token request failed: invalid_client");
		when(oauth.getAccessToken()).thenThrow(failure);

		// act

		var hubConnection = build(SignalRUtils.createConnectionBuilder("http://127.0.0.1:1", Map.of(), oauth, null, 5, NO_TLS));

		// assert

		assertThat(catchThrowable(() -> hubConnection.start().blockingAwait())).isSameAs(failure);
	}

	@Test
	public void shouldUseTheTlsMaterial() throws Exception {

		// arrange

		var tls = TlsMaterial.builder().withEnabled(true).withServerHostNames(new String[] { "127.0.0.1" }).build();
		var unknownTls = TlsMaterial.builder().withEnabled(true).build();
		tls.setVerifyHostname(true);

		try (var hub = createHub(tls.getServerKeyStoreSSLContext())) {

			var url = "https://127.0.0.1:" + hub.getPort();

			// act

			var trusting = build(SignalRUtils.createConnectionBuilder(url, Map.of("x-source", "1"), null, null, 5, tls));
			var distrusting = build(SignalRUtils.createConnectionBuilder(url, Map.of("x-source", "2"), null, null, 5, unknownTls));

			// assert

			start(trusting);
			assertThat(hub.takeHandshake().headers()).containsEntry("x-source", "1");
			assertThat(catchThrowable(() -> distrusting.start().blockingAwait())).hasMessage("There was an error starting the WebSocket transport.");
			stop(trusting);
		}
	}

	@Test
	public void shouldAcceptACertificateForAnotherHostUnlessHostnamesAreVerified() throws Exception {

		// arrange

		var lenientTls = TlsMaterial.builder().withEnabled(true).withServerHostNames(new String[] { "other-host.example" }).build();

		try (var hub = createHub(lenientTls.getServerKeyStoreSSLContext())) {

			var url = "https://127.0.0.1:" + hub.getPort();

			// act

			var lenient = build(SignalRUtils.createConnectionBuilder(url, Map.of(), null, null, 5, lenientTls));

			// assert

			start(lenient);
			stop(lenient);

			lenientTls.setVerifyHostname(true);
			var strict = build(SignalRUtils.createConnectionBuilder(url, Map.of(), null, null, 5, lenientTls));
			assertThat(catchThrowable(() -> strict.start().blockingAwait())).hasMessage("There was an error starting the WebSocket transport.");
		}
	}

	@Test
	public void shouldGiveUpWhenTheHubDoesNotAnswerWithinTheTimeout() throws Exception {

		// arrange

		try (var hub = new RecordingWebSocketServer()) {

			var hubConnection = build(SignalRUtils.createConnectionBuilder("http://127.0.0.1:" + hub.getPort(), Map.of(), null, null, 1, NO_TLS));

			// act

			var thrown = catchThrowable(() -> hubConnection.start().blockingAwait(10, TimeUnit.SECONDS));

			// assert

			assertThat(thrown).hasMessageContaining("Timed out waiting for the server to respond to the handshake message.");
			assertThat(hub.takeMessage()).isEqualTo("{\"protocol\":\"json\",\"version\":1}" + END_OF_MESSAGE);
		}
	}

	@Test
	public void shouldOnlyChangeWhatIsConfigured() {

		// arrange

		var connectionBuilder = mock(HttpHubConnectionBuilder.class, RETURNS_SELF);

		try (var library = mockStatic(HubConnectionBuilder.class)) {

			library.when(() -> HubConnectionBuilder.create("http://hub.example")).thenReturn(connectionBuilder);

			// act

			var result = SignalRUtils.createConnectionBuilder("http://hub.example", new HashMap<>(), null, "", Integer.MAX_VALUE, NO_TLS);

			// assert

			assertThat(result).isSameAs(connectionBuilder);
			verify(connectionBuilder).withHandshakeResponseTimeout(2_147_483_647_000L);
			verifyNoMoreInteractions(connectionBuilder);
		}
	}

	@Test
	public void shouldThrowWhenCustomHeadersNull() {

		// act

		var thrown = catchThrowable(() -> SignalRUtils.createConnectionBuilder("http://hub.example", null, null, null, 5, NO_TLS));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("customHeaders is required");
	}

	@Test
	public void shouldThrowWhenTlsNull() {

		// act

		var thrown = catchThrowable(() -> SignalRUtils.createConnectionBuilder("http://hub.example", Map.of(), null, null, 5, null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("tls is required");
	}

	@Test
	public void shouldThrowWhenUrlMissing() {

		for (var url : new String[] { null, "" }) {

			// act

			var thrown = catchThrowable(() -> SignalRUtils.createConnectionBuilder(url, Map.of(), null, null, 5, NO_TLS));

			// assert

			assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
		}
	}

	// the hub would otherwise see two values and choose one

	@Test
	public void shouldSendOnlyTheTokenWhenAnAuthorizationHeaderIsConfiguredToo() throws Exception {

		// arrange

		var oauth = mock(OAuthMaterial.class);
		when(oauth.getAccessToken()).thenReturn(new BearerAccessToken("oauth-1"));

		for (var name : new String[] { "Authorization", "authorization", "AUTHORIZATION" }) {
			try (var hub = createHub(null)) {

				var url = "http://127.0.0.1:" + hub.getPort();
				var customHeaders = Map.of(name, "mine", "X-Source", "keycloak");

				for (var expected : new String[] { "Bearer oauth-1", "Bearer token-1", "mine" }) {

					// act

					var hubConnection = build(SignalRUtils.createConnectionBuilder(url, customHeaders, expected.endsWith("oauth-1") ? oauth : null, expected.endsWith("token-1") ? "token-1" : " ", 5, NO_TLS));

					// assert

					start(hubConnection);
					var headers = hub.takeHandshake().headers();
					assertThat(headers).containsEntry("X-Source", "keycloak");
					assertThat(headers.entrySet()).filteredOn(header -> header.getKey().equalsIgnoreCase("Authorization")).as(name).extracting(Map.Entry::getValue).containsExactly(expected);
					stop(hubConnection);
				}
			}
		}
	}

	@Test
	public void shouldThrowWhenHttpDoesNotAllowAHeader() {

		// act

		var thrown = catchThrowable(() -> SignalRUtils.createConnectionBuilder("http://localhost/hub", Map.of("X-API-Key", "s\u00fcess"), null, null, 5, NO_TLS));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("the header 'X-API-Key' cannot be sent: it has characters that HTTP does not allow");
	}
}
