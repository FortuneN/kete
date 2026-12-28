package io.github.fortunen.kete.unittests.utils.websocketutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import java.net.ConnectException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import javax.net.SocketFactory;

import org.java_websocket.client.WebSocketClient;
import org.java_websocket.drafts.Draft_6455;
import org.java_websocket.protocols.Protocol;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.testutils.RecordingHttpServer;
import io.github.fortunen.kete.testutils.RecordingWebSocketServer;
import io.github.fortunen.kete.testutils.SilentServer;
import io.github.fortunen.kete.utils.WebSocketUtils;

public class connectTests {

	private static final WebSocketUtils.Settings DEFAULT_SETTINGS = new WebSocketUtils.Settings(null, null, 5, TimeUnit.SECONDS, null);

	private static RecordingWebSocketServer createServerWithProtocol(String protocol) {
		return new RecordingWebSocketServer(message -> null, null, new Draft_6455(List.of(), List.of(new Protocol(protocol))));
	}

	private static WebSocketUtils.Settings createSettings(String subprotocols) {
		return new WebSocketUtils.Settings(WebSocketUtils.createDraft(subprotocols), null, 5, TimeUnit.SECONDS, null);
	}

	private static SocketFactory createFailingSocketFactory(Socket socket) throws Exception {

		var socketFactory = mock(SocketFactory.class);

		when(socketFactory.createSocket()).thenReturn(socket);
		doThrow(new ConnectException("refused")).when(socket).connect(any(), anyInt());

		return socketFactory;
	}

	@Test
	public void shouldConnectWithTheHandshakeHeaders() throws Exception {

		// arrange

		var log = mock(Logger.class);

		try (var server = new RecordingWebSocketServer()) {

			// act

			var client = WebSocketUtils.connect("ws://127.0.0.1:" + server.getPort() + "/events?x=1", Map.of("x-source", "keycloak \"25\"; a=b"), DEFAULT_SETTINGS, log);

			// assert

			var handshake = server.takeHandshake();
			assertThat(client.isOpen()).isTrue();
			assertThat(handshake.path()).isEqualTo("/events?x=1");
			assertThat(handshake.headers()).containsEntry("x-source", "keycloak \"25\"; a=b").doesNotContainKeys("Authorization", "Sec-WebSocket-Protocol");
			client.send("hello");
			assertThat(server.takeMessage()).isEqualTo("hello");
			verifyNoInteractions(log);
			client.closeBlocking();
		}
	}

	@Test
	public void shouldAgreeOnASubprotocolAndStillSendTheHandshakeHeaders() throws Exception {

		// arrange

		try (var server = createServerWithProtocol("kete.v1")) {

			// act

			var client = WebSocketUtils.connect("ws://127.0.0.1:" + server.getPort() + "/events", Map.of("x-source", "keycloak"), createSettings("kete.v2,kete.v1"), mock(Logger.class));

			// assert

			var handshake = server.takeHandshake();
			assertThat(client.isOpen()).isTrue();
			assertThat(client.getProtocol()).isEqualTo(new Protocol("kete.v1"));
			assertThat(handshake.path()).isEqualTo("/events");
			assertThat(handshake.headers().get("Sec-WebSocket-Protocol").replace(" ", "")).isEqualTo("kete.v2,kete.v1");
			assertThat(handshake.headers()).containsEntry("x-source", "keycloak");
			client.closeBlocking();
		}
	}

	@Test
	public void shouldFailWhenTheServerKnowsNoneOfTheSubprotocols() throws Exception {

		// arrange

		try (var server = createServerWithProtocol("other")) {

			var url = "ws://127.0.0.1:" + server.getPort();

			// act

			var thrown = catchThrowable(() -> WebSocketUtils.connect(url, Map.of(), createSettings("kete.v1"), mock(Logger.class)));

			// assert

			assertThat(thrown).isInstanceOf(RuntimeException.class).hasMessage("failed to connect to WebSocket server at " + url);
		}
	}

	@Test
	public void shouldUseTheSocketFactory() throws Exception {

		// arrange

		var tls = TlsMaterial.builder().withEnabled(true).withServerHostNames(new String[] { "127.0.0.1" }).build();
		var settings = new WebSocketUtils.Settings(null, WebSocketUtils.createSocketFactory(tls), 5, TimeUnit.SECONDS, null);

		try (var server = new RecordingWebSocketServer(message -> null, tls.getServerKeyStoreSSLContext(), new Draft_6455())) {

			var url = "wss://127.0.0.1:" + server.getPort();

			// act

			var client = WebSocketUtils.connect(url, Map.of(), settings, mock(Logger.class));
			var thrown = catchThrowable(() -> WebSocketUtils.connect(url, Map.of(), DEFAULT_SETTINGS, mock(Logger.class)));

			// assert - without the factory only the certificates of the system are trusted

			assertThat(client.isOpen()).isTrue();
			assertThat(client.hasSSLSupport()).isTrue();
			assertThat(thrown).isInstanceOf(RuntimeException.class).hasMessage("failed to connect to WebSocket server at " + url);
			client.closeBlocking();
		}
	}

	@Test
	public void shouldLimitOpeningTheSocketWithASubprotocol() throws Exception {

		// arrange

		var socket = mock(Socket.class);
		var settings = new WebSocketUtils.Settings(WebSocketUtils.createDraft("kete.v1"), createFailingSocketFactory(socket), 7, TimeUnit.SECONDS, null);

		// act

		var thrown = catchThrowable(() -> WebSocketUtils.connect("ws://127.0.0.1:1/events", Map.of(), settings, mock(Logger.class)));

		// assert

		assertThat(thrown).isInstanceOf(RuntimeException.class).hasMessage("failed to connect to WebSocket server at ws://127.0.0.1:1/events");
		verify(socket).connect(new InetSocketAddress("127.0.0.1", 1), 7000);
	}

	@Test
	public void shouldChangeTheConnectionLostTimeoutOnlyWhenConfigured() throws Exception {

		// arrange

		var libraryClient = mock(WebSocketClient.class, withSettings().useConstructor(URI.create("ws://127.0.0.1")).defaultAnswer(CALLS_REAL_METHODS));

		try (var server = new RecordingWebSocketServer()) {

			var url = "ws://127.0.0.1:" + server.getPort();

			// act

			var unset = WebSocketUtils.connect(url, Map.of(), DEFAULT_SETTINGS, mock(Logger.class));
			var set = WebSocketUtils.connect(url, Map.of(), new WebSocketUtils.Settings(null, null, 5, TimeUnit.SECONDS, 7), mock(Logger.class));
			var off = WebSocketUtils.connect(url, Map.of(), new WebSocketUtils.Settings(null, null, 5, TimeUnit.SECONDS, 0), mock(Logger.class));

			// assert

			assertThat(unset.getConnectionLostTimeout()).isEqualTo(libraryClient.getConnectionLostTimeout());
			assertThat(set.getConnectionLostTimeout()).isEqualTo(7);
			assertThat(off.getConnectionLostTimeout()).isZero();
			unset.closeBlocking();
			set.closeBlocking();
			off.closeBlocking();
		}
	}

	@Test
	public void shouldGiveUpOnAServerThatNeverAnswersAndHangUp() throws Exception {

		// arrange

		try (var server = new SilentServer()) {

			var url = "ws://127.0.0.1:" + server.getPort();

			var expectedConnections = new AtomicInteger();

			for (var draft : new Draft_6455[] { null, WebSocketUtils.createDraft("kete.v1") }) {

				var settings = new WebSocketUtils.Settings(draft, null, 500, TimeUnit.MILLISECONDS, null);
				expectedConnections.incrementAndGet();

				// act

				var thrown = catchThrowable(() -> WebSocketUtils.connect(url, Map.of(), settings, mock(Logger.class)));

				// assert

				assertThat(thrown).isInstanceOf(RuntimeException.class).hasMessage("failed to connect to WebSocket server at " + url);
				await().atMost(Duration.ofSeconds(5)).until(() -> server.getAcceptedConnections() == expectedConnections.get() && server.getOpenConnections() == 0);
			}
		}
	}

	@Test
	public void shouldFailWhenTheServerIsNoWebSocketServer() throws Exception {

		// arrange

		try (var server = new RecordingHttpServer(404, "text/plain", "not found")) {

			var url = server.getUrl().replace("http://", "ws://") + "/events";

			// act

			var thrown = catchThrowable(() -> WebSocketUtils.connect(url, Map.of(), DEFAULT_SETTINGS, mock(Logger.class)));

			// assert

			assertThat(thrown).isInstanceOf(RuntimeException.class).hasMessage("failed to connect to WebSocket server at " + url);
		}
	}

	@Test
	public void shouldRejectAUrlThatCannotBeRead() {

		// act

		var thrown = catchThrowable(() -> WebSocketUtils.connect("ws://hub.example/${realmLowerCase}", Map.of(), DEFAULT_SETTINGS, mock(Logger.class)));

		// assert

		assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	public void shouldThrowWhenUrlNull() {

		// act

		var thrown = catchThrowable(() -> WebSocketUtils.connect(null, Map.of(), DEFAULT_SETTINGS, mock(Logger.class)));

		// assert

		assertThat(thrown).isInstanceOf(NullPointerException.class);
	}

	@Test
	public void shouldThrowWhenSettingsNull() {

		// act

		var thrown = catchThrowable(() -> WebSocketUtils.connect("ws://127.0.0.1:1", Map.of(), null, mock(Logger.class)));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("settings is required");
	}

	@Test
	public void shouldThrowWhenLogNull() {

		// act

		var thrown = catchThrowable(() -> WebSocketUtils.connect("ws://127.0.0.1:1", Map.of(), DEFAULT_SETTINGS, null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("log is required");
	}

	@Test
	public void shouldNotOverflowWithTheLongestConnectionTimeout() throws Exception {

		// arrange

		var socket = mock(Socket.class);
		var settings = new WebSocketUtils.Settings(WebSocketUtils.createDraft("kete.v1"), createFailingSocketFactory(socket), Integer.MAX_VALUE, TimeUnit.SECONDS, null);

		// act

		catchThrowable(() -> WebSocketUtils.connect("ws://127.0.0.1:1/events", Map.of(), settings, mock(Logger.class)));

		// assert

		verify(socket).connect(new InetSocketAddress("127.0.0.1", 1), Integer.MAX_VALUE);
	}
}
