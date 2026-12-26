package io.github.fortunen.kete.unittests.destinations.websocketdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PipedInputStream;
import java.io.PipedOutputStream;
import java.net.ConnectException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import javax.net.SocketFactory;

import org.apache.commons.lang3.StringUtils;
import org.java_websocket.drafts.Draft_6455;
import org.java_websocket.protocols.Protocol;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.nimbusds.oauth2.sdk.token.BearerAccessToken;

import io.github.fortunen.kete.OAuthMaterial;
import io.github.fortunen.kete.destinations.websocket.WebSocketDestination;
import io.github.fortunen.kete.destinations.websocket.WebSocketDestinationConfig;
import lombok.SneakyThrows;

public class initializeTests {

	private static final String URL = "ws://127.0.0.1:1/events";

	private Socket socket;
	private InMemoryServer server;
	private SocketFactory socketFactory;
	private WebSocketDestination destination;
	private WebSocketDestinationConfig config;

	@BeforeEach
	void setUp() throws Exception {

		socket = mock(Socket.class);
		server = new InMemoryServer();
		socketFactory = mock(SocketFactory.class);
		config = mock(WebSocketDestinationConfig.class);

		when(config.getUrl()).thenReturn(URL);
		when(socket.getOutputStream()).thenReturn(server);
		when(socketFactory.createSocket()).thenReturn(socket);
		when(socket.getInputStream()).thenReturn(server.answers);
		when(config.getSocketFactory()).thenReturn(socketFactory);
		when(config.getConnectionTimeoutSeconds()).thenReturn(5);
		when(config.getConnectionTimeoutUnit()).thenReturn(TimeUnit.SECONDS);
		when(config.getCustomHeaders()).thenReturn(Map.of("x-source", "keycloak"));

		destination = new WebSocketDestination();
		destination.setConfig(config);
	}

	@AfterEach
	void tearDown() {
		destination.close();
	}

	@Test
	public void shouldConnectWithTheConfiguredSettings() throws Exception {

		// arrange

		var oauth = mock(OAuthMaterial.class);
		when(config.getOauth()).thenReturn(oauth);
		when(config.isOauthEnabled()).thenReturn(true);
		when(config.isHasConnectionLostTimeout()).thenReturn(true);
		when(config.getConnectionLostTimeoutSeconds()).thenReturn(7);
		when(oauth.getAccessToken()).thenReturn(new BearerAccessToken("token-1"));
		when(config.getDraft()).thenReturn(new Draft_6455(List.of(), List.of(new Protocol("kete.v1"))));

		// act

		destination.doInitialize();

		// assert

		assertThat(destination.isHealthy()).isTrue();
		assertThat(destination.getWebSocketClient().getConnectionLostTimeout()).isEqualTo(7);
		assertThat(server.handshake).contains("GET /events HTTP/1.1", "x-source: keycloak", "Authorization: Bearer token-1", "Sec-WebSocket-Protocol: kete.v1");
		verify(socket).connect(new InetSocketAddress("127.0.0.1", 1), 5000);
	}

	@Test
	public void shouldConnectWithoutOptionalSettings() {

		// act

		destination.doInitialize();

		// assert

		assertThat(destination.isHealthy()).isTrue();
		assertThat(destination.getWebSocketClient().getConnectionLostTimeout()).isEqualTo(60);
		assertThat(server.handshake).contains("x-source: keycloak").doesNotContain("Authorization", "Sec-WebSocket-Protocol");
	}

	@Test
	public void shouldFailWhenTheServerCannotBeReached() throws Exception {

		// arrange

		doThrow(new ConnectException("refused")).when(socket).connect(any(), anyInt());

		// act

		var thrown = catchThrowable(() -> destination.doInitialize());

		// assert

		assertThat(thrown)
			.isInstanceOf(RuntimeException.class)
			.hasMessage("failed to connect to WebSocket server at ws://127.0.0.1:1/events");
	}

	@Test
	public void shouldNotConnectBeforeTheFirstEventWhenTheUrlIsTemplated() {

		// arrange

		when(config.isUrlTemplated()).thenReturn(true);

		// act

		destination.doInitialize();

		// assert

		assertThat(destination.getWebSocketClient()).isNull();
		verifyNoInteractions(socketFactory);
	}

	private static final class InMemoryServer extends ByteArrayOutputStream {

		private volatile String handshake;
		private final PipedInputStream answers = new PipedInputStream();
		private final PipedOutputStream answersSink = new PipedOutputStream();

		private InMemoryServer() throws IOException {
			answersSink.connect(answers);
		}

		// the client flushes once per frame: the first one is the handshake request, any later one is the close frame

		@Override
		@SneakyThrows
		public void flush() {

			if (handshake != null) {
				answersSink.close();
				return;
			}

			handshake = toString(StandardCharsets.UTF_8);

			var key = StringUtils.substringBetween(handshake, "Sec-WebSocket-Key: ", "\r\n");
			var protocol = StringUtils.substringBetween(handshake, "Sec-WebSocket-Protocol: ", "\r\n");
			var accept = MessageDigest.getInstance("SHA-1").digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").getBytes(StandardCharsets.US_ASCII));
			var answer = "HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: " + Base64.getEncoder().encodeToString(accept) + "\r\n";

			answersSink.write((answer + (protocol == null ? "" : "Sec-WebSocket-Protocol: " + protocol + "\r\n") + "\r\n").getBytes(StandardCharsets.US_ASCII));
			answersSink.flush();
		}
	}

	@Test
	public void shouldStayConnectedWhateverTheServerSends() {

		// arrange

		destination.doInitialize();
		var client = destination.getWebSocketClient();

		// act

		client.onMessage("hello");
		client.onError(new IllegalStateException("unreadable frame"));

		// assert

		assertThat(destination.isHealthy()).isTrue();
	}

	@Test
	public void shouldStayConnectedWhateverTheServerSendsWithASubProtocol() {

		// arrange

		when(config.getDraft()).thenReturn(new Draft_6455(List.of(), List.of(new Protocol("kete.v1"))));
		destination.doInitialize();
		var client = destination.getWebSocketClient();

		// act

		client.onMessage("hello");
		client.onError(new IllegalStateException("unreadable frame"));

		// assert

		assertThat(destination.isHealthy()).isTrue();
	}
}
