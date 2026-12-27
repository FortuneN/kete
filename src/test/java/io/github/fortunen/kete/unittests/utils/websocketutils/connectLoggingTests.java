package io.github.fortunen.kete.unittests.utils.websocketutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.net.ConnectException;
import java.net.Socket;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import javax.net.SocketFactory;

import org.java_websocket.drafts.Draft_6455;
import org.java_websocket.protocols.Protocol;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;

import io.github.fortunen.kete.testutils.RecordingWebSocketServer;
import io.github.fortunen.kete.utils.WebSocketUtils;

public class connectLoggingTests {

	private static final String CLOSED = "WebSocket closed: code={}, reason={}, remote={}";

	private static WebSocketUtils.Settings createSettings(String subprotocols, SocketFactory socketFactory) {
		return new WebSocketUtils.Settings(WebSocketUtils.createDraft(subprotocols), socketFactory, 5, TimeUnit.SECONDS, null);
	}

	private static RecordingWebSocketServer createServer() {
		return new RecordingWebSocketServer(message -> null, null, new Draft_6455(List.of(), List.of(new Protocol("kete.v1"), new Protocol(""))));
	}

	@Test
	public void shouldLogAtDebugLevelThatTheServerHungUp() throws Exception {

		for (var subprotocols : new String[] { null, "kete.v1" }) {

			// arrange

			var log = mock(Logger.class);

			try (var server = createServer()) {

				var client = WebSocketUtils.connect("ws://127.0.0.1:" + server.getPort(), Map.of(), createSettings(subprotocols, null), log);
				server.takeHandshake();

				// act

				server.hangUp(4001, "maintenance");

				// assert

				verify(log, timeout(5000)).debug(CLOSED, 4001, "maintenance", true);
				verifyNoMoreInteractions(log);
				assertThat(client.isOpen()).isFalse();
			}
		}
	}

	@Test
	public void shouldLogAtDebugLevelThatTheClientHungUp() throws Exception {

		// arrange

		var log = mock(Logger.class);

		try (var server = createServer()) {

			var client = WebSocketUtils.connect("ws://127.0.0.1:" + server.getPort(), Map.of(), createSettings(null, null), log);

			// act

			client.closeBlocking();

			// assert

			verify(log).debug(CLOSED, 1000, "", false);
			verifyNoMoreInteractions(log);
			assertThat(server.takeCloseCode()).isEqualTo(1000);
		}
	}

	@Test
	public void shouldWarnWhyTheServerCannotBeReached() throws Exception {

		for (var subprotocols : new String[] { null, "kete.v1" }) {

			// arrange

			var log = mock(Logger.class);
			var socket = mock(Socket.class);
			var failure = new ConnectException("refused");
			var socketFactory = mock(SocketFactory.class);
			when(socketFactory.createSocket()).thenReturn(socket);
			doThrow(failure).when(socket).connect(any(), anyInt());

			// act

			var thrown = catchThrowable(() -> WebSocketUtils.connect("ws://127.0.0.1:1", Map.of(), createSettings(subprotocols, socketFactory), log));

			// assert

			assertThat(thrown).hasMessage("failed to connect to WebSocket server at ws://127.0.0.1:1");
			verify(log).warn("WebSocket error", failure);
			verify(log, timeout(5000)).debug(CLOSED, -1, "refused", false);
			verifyNoMoreInteractions(log);
		}
	}

	@Test
	public void shouldIgnoreWhatTheServerSends() throws Exception {

		// arrange

		var log = mock(Logger.class);

		try (var server = createServer()) {

			var client = WebSocketUtils.connect("ws://127.0.0.1:" + server.getPort(), Map.of(), createSettings(null, null), log);
			await().atMost(Duration.ofSeconds(5)).until(() -> server.getOpenConnections() == 1);

			// act

			server.send("hello");
			client.send("still here");

			// assert

			assertThat(server.takeMessage()).isEqualTo("still here");
			client.closeBlocking();
			verify(log).debug(CLOSED, 1000, "", false);
			verifyNoMoreInteractions(log);
		}
	}
}
