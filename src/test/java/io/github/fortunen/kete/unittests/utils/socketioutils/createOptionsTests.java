package io.github.fortunen.kete.unittests.utils.socketioutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.testutils.FakeSocketioServer;
import io.github.fortunen.kete.utils.SocketIOUtils;
import io.socket.client.IO;
import okhttp3.OkHttpClient;

public class createOptionsTests {

	private static final TlsMaterial NO_TLS = TlsMaterial.builder().build();

	@Test
	public void shouldKeepTheValuesOfTheLibraryForWhatIsNotConfigured() {

		// arrange - the three values that KETE always sets itself

		var expected = new IO.Options();
		expected.timeout = 7000;
		expected.forceNew = true;
		expected.reconnection = true;

		// act

		var options = SocketIOUtils.createOptions(null, 7, Map.of(), NO_TLS);

		// assert

		assertThat(options).usingRecursiveComparison().isEqualTo(expected);
		assertThat(options.path).isNull();
		assertThat(options.callFactory).isNull();
		assertThat(options.extraHeaders).isNull();
		assertThat(options.webSocketFactory).isNull();
	}

	@Test
	public void shouldApplyThePathTheTimeoutAndTheHeaders() {

		// arrange

		var customHeaders = new HashMap<>(Map.of("x-source", "keycloak", "X-Empty", ""));

		// act

		var options = SocketIOUtils.createOptions("/custom/", Integer.MAX_VALUE, customHeaders, NO_TLS);

		// assert

		customHeaders.clear();
		assertThat(options.path).isEqualTo("/custom/");
		assertThat(options.timeout).isEqualTo(2_147_483_647_000L);
		assertThat(options.extraHeaders).isEqualTo(Map.of("x-source", List.of("keycloak"), "X-Empty", List.of("")));
	}

	@Test
	public void shouldConnectWithThePathAndTheHeaders() throws Exception {

		// arrange

		try (var server = new FakeSocketioServer()) {

			// act

			var options = SocketIOUtils.createOptions("/custom/", 5, Map.of("x-source", "keycloak \"25\"; a=b"), NO_TLS);

			// assert

			var socket = IO.socket(URI.create(server.getUrl()), options);
			SocketIOUtils.connect(socket, 5);
			var handshake = server.takeHandshake();
			assertThat(handshake.path()).isEqualTo("/custom/");
			assertThat(handshake.headers().get("x-source")).containsExactly("keycloak \"25\"; a=b");
			socket.close();
		}
	}

	@Test
	public void shouldNotShareAConnectionBetweenTwoRoutes() throws Exception {

		// arrange

		try (var server = new FakeSocketioServer(); var otherServer = new FakeSocketioServer()) {

			// act

			var first = SocketIOUtils.createOptions(null, 5, Map.of("x-route", "1"), NO_TLS);
			var second = SocketIOUtils.createOptions(null, 5, Map.of("x-route", "2"), NO_TLS);

			// assert - a shared connection would send one handshake, with the headers of the first route

			var firstSocket = IO.socket(URI.create(server.getUrl() + "/first"), first);
			SocketIOUtils.connect(firstSocket, 5);
			assertThat(server.takeHandshake().headers().get("x-route")).containsExactly("1");
			var secondSocket = IO.socket(URI.create(server.getUrl() + "/second"), second);
			assertThat(secondSocket.io()).isNotSameAs(firstSocket.io());
			secondSocket.connect();
			assertThat(server.takeHandshake().headers().get("x-route")).containsExactly("2");
			firstSocket.close();
			secondSocket.close();
		}
	}

	@Test
	public void shouldTryAgainWhenTheFirstConnectionFails() throws Exception {

		// arrange

		try (var server = new FakeSocketioServer()) {

			server.failNextConnections(1);

			// act

			var options = SocketIOUtils.createOptions(null, 5, Map.of(), NO_TLS);

			// assert

			options.reconnectionDelay = 10;
			options.reconnectionDelayMax = 10;
			var socket = IO.socket(URI.create(server.getUrl()), options);
			SocketIOUtils.connect(socket, 5);
			assertThat(socket.connected()).isTrue();
			socket.close();
		}
	}

	@Test
	public void shouldUseTheTlsMaterial() throws Exception {

		// arrange

		var tls = TlsMaterial.builder().withEnabled(true).withServerHostNames(new String[] { "127.0.0.1" }).build();

		try (var server = new FakeSocketioServer(true, tls.getServerKeyStoreSSLContext())) {

			// act

			var options = SocketIOUtils.createOptions(null, 7, Map.of(), tls);

			// assert

			var client = (OkHttpClient) options.callFactory;
			var libraryClient = new OkHttpClient();
			var socket = IO.socket(URI.create(server.getUrl()), options);
			SocketIOUtils.connect(socket, 5);
			assertThat(socket.connected()).isTrue();
			assertThat(options.webSocketFactory).isSameAs(client);
			assertThat(client.readTimeoutMillis()).isEqualTo(60_000);
			assertThat(client.connectTimeoutMillis()).isEqualTo(libraryClient.connectTimeoutMillis());
			assertThat(client.writeTimeoutMillis()).isEqualTo(libraryClient.writeTimeoutMillis());
			socket.close();
		}
	}

	@Test
	public void shouldNotTrustAnUnknownCertificate() throws Exception {

		// arrange

		var serverTls = TlsMaterial.builder().withEnabled(true).withServerHostNames(new String[] { "127.0.0.1" }).build();

		try (var server = new FakeSocketioServer(true, serverTls.getServerKeyStoreSSLContext())) {

			// act

			var options = SocketIOUtils.createOptions(null, 5, Map.of(), TlsMaterial.builder().withEnabled(true).build());

			// assert

			var socket = IO.socket(URI.create(server.getUrl()), options);
			var thrown = catchThrowable(() -> SocketIOUtils.connect(socket, 1));
			assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("failed to connect to Socket.IO server within 1 seconds");
			socket.close();
		}
	}

	@Test
	public void shouldVerifyTheHostnameOnlyWhenConfigured() {

		// arrange

		var tls = TlsMaterial.builder().withEnabled(true).build();
		var strictTls = TlsMaterial.builder().withEnabled(true).build();
		strictTls.setVerifyHostname(true);

		// act

		var options = SocketIOUtils.createOptions(null, 5, Map.of(), tls);
		var strictOptions = SocketIOUtils.createOptions(null, 5, Map.of(), strictTls);

		// assert

		var libraryVerifier = new OkHttpClient().hostnameVerifier();
		assertThat(((OkHttpClient) options.callFactory).hostnameVerifier()).isNotSameAs(libraryVerifier);
		assertThat(((OkHttpClient) strictOptions.callFactory).hostnameVerifier()).isSameAs(libraryVerifier);
	}

	@Test
	public void shouldThrowWhenCustomHeadersNull() {

		// act

		var thrown = catchThrowable(() -> SocketIOUtils.createOptions(null, 5, null, NO_TLS));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("customHeaders is required");
	}

	@Test
	public void shouldThrowWhenTlsNull() {

		// act

		var thrown = catchThrowable(() -> SocketIOUtils.createOptions(null, 5, Map.of(), null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("tls is required");
	}

	// without WebSocket, the server lets a request wait until its next ping: 25 seconds by default

	@Test
	public void shouldWaitForTheServerAtLeastAsLongAsTheLibraryDoesWithoutTls() {

		// arrange

		var tls = TlsMaterial.builder().withEnabled(true).build();

		for (var timeout : Map.of(1, 60_000, 60, 60_000, 61, 61_000, Integer.MAX_VALUE, Integer.MAX_VALUE).entrySet()) {

			// act

			var options = SocketIOUtils.createOptions(null, timeout.getKey(), Map.of(), tls);

			// assert

			assertThat(((OkHttpClient) options.callFactory).readTimeoutMillis()).as(String.valueOf(timeout.getKey())).isEqualTo(timeout.getValue());
		}
	}

	@Test
	public void shouldRejectAHeaderThatCannotBeSent() {

		for (var header : List.of(Map.of("X Y", "1"), Map.of("X-\u00DF", "1"), Map.of("", "1"), Map.of("X-City", "K\u00F6ln"), Map.of("X-Y", "1\r\nX-Forged: 2"))) {

			// act

			var thrown = catchThrowable(() -> SocketIOUtils.createOptions(null, 5, header, TlsMaterial.builder().build()));

			// assert

			assertThat(thrown).as(header.toString()).isInstanceOf(IllegalArgumentException.class);
		}
	}
}
