package io.github.fortunen.kete.unittests.utils.socketioutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import io.github.fortunen.kete.testutils.FakeSocketioServer;
import io.github.fortunen.kete.utils.SocketIOUtils;
import io.socket.client.IO;
import io.socket.client.Socket;
import io.socket.emitter.Emitter;

public class connectTests {

	private static Socket createSocket(String url) {

		var options = new IO.Options();

		options.forceNew = true;

		return IO.socket(URI.create(url), options);
	}

	@Test
	public void shouldWaitUntilTheServerHasAcceptedTheNamespace() throws Exception {

		// arrange

		try (var server = new FakeSocketioServer()) {

			var socket = createSocket(SocketIOUtils.createSocketUrl(server.getUrl(), "events"));

			// act

			SocketIOUtils.connect(socket, 5);

			// assert

			assertThat(socket.connected()).isTrue();
			assertThat(server.takePacket()).isEqualTo("40/events,");
			assertThat(server.takeHandshake().path()).isEqualTo("/socket.io/");
			socket.close();
		}
	}

	@Test
	public void shouldSucceedWhenTheServerAcceptsAtOnce() {

		// arrange

		var socket = mock(Socket.class);
		var listener = ArgumentCaptor.forClass(Emitter.Listener.class);
		when(socket.on(eq("connect"), listener.capture())).thenReturn(socket);
		when(socket.connect()).thenAnswer(invocation -> {
			listener.getValue().call();
			return socket;
		});

		// act

		var thrown = catchThrowable(() -> SocketIOUtils.connect(socket, 0));

		// assert

		assertThat(thrown).isNull();
	}

	@Test
	public void shouldFailWhenTheServerDoesNotAcceptTheNamespaceInTime() throws Exception {

		// arrange

		try (var server = new FakeSocketioServer(false, null)) {

			var start = System.nanoTime();
			var socket = createSocket(server.getUrl());

			// act

			var thrown = catchThrowable(() -> SocketIOUtils.connect(socket, 1));

			// assert

			assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("failed to connect to Socket.IO server within 1 seconds");
			assertThat(Duration.ofNanos(System.nanoTime() - start)).isBetween(Duration.ofMillis(900), Duration.ofSeconds(4));
			assertThat(server.takePacket()).isEqualTo("40");
			socket.close();
		}
	}

	@Test
	public void shouldListenBeforeItConnects() {

		// arrange

		var socket = mock(Socket.class);

		// act

		var thrown = catchThrowable(() -> SocketIOUtils.connect(socket, 0));

		// assert

		var inOrder = inOrder(socket);
		inOrder.verify(socket).on(eq("connect"), any());
		inOrder.verify(socket).connect();
		inOrder.verifyNoMoreInteractions();
		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("failed to connect to Socket.IO server within 0 seconds");
	}

	@Test
	public void shouldThrowWhenSocketNull() {

		// act

		var thrown = catchThrowable(() -> SocketIOUtils.connect(null, 5));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("socket is required");
	}
}
