package io.github.fortunen.kete.unittests.utils.zeromqutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.zeromq.SocketType;
import org.zeromq.ZContext;
import org.zeromq.ZMQ.Socket;

import io.github.fortunen.kete.utils.ZeroMQUtils;

public class configureSocketTests {

	private static Socket createSocketMock() {

		var socket = mock(Socket.class);

		when(socket.setLinger(anyInt())).thenReturn(true);
		when(socket.setSndHWM(anyInt())).thenReturn(true);
		when(socket.setSendTimeOut(anyInt())).thenReturn(true);

		return socket;
	}

	@Test
	public void shouldApplyEverySetting() {

		// arrange

		try (var context = new ZContext(); var socket = context.createSocket(SocketType.PUSH)) {

			// act

			ZeroMQUtils.configureSocket(socket, 250, 5, 7);

			// assert

			assertThat(socket.getLinger()).isEqualTo(250);
			assertThat(socket.getSndHWM()).isEqualTo(5);
			assertThat(socket.getSendTimeOut()).isEqualTo(7000);
		}
	}

	@Test
	public void shouldApplyTheSmallestValues() {

		// arrange

		try (var context = new ZContext(); var socket = context.createSocket(SocketType.PUSH)) {

			// act

			ZeroMQUtils.configureSocket(socket, -1, 0, 0);

			// assert

			assertThat(socket.getLinger()).isEqualTo(-1);
			assertThat(socket.getSndHWM()).isZero();
			assertThat(socket.getSendTimeOut()).isZero();
			socket.setLinger(0);
		}
	}

	@Test
	public void shouldKeepTheValuesOfTheLibraryForWhatIsNotConfigured() {

		// arrange

		try (var context = new ZContext(); var socket = context.createSocket(SocketType.PUB); var untouchedSocket = context.createSocket(SocketType.PUB)) {

			// act

			ZeroMQUtils.configureSocket(socket, 0, null, null);

			// assert

			assertThat(socket.getLinger()).isZero();
			assertThat(socket.getSndHWM()).isEqualTo(untouchedSocket.getSndHWM());
			assertThat(socket.getSendTimeOut()).isEqualTo(untouchedSocket.getSendTimeOut());
		}
	}

	@Test
	public void shouldNotTouchWhatIsNotConfigured() {

		// arrange

		var socket = createSocketMock();

		// act

		ZeroMQUtils.configureSocket(socket, 250, null, null);

		// assert

		verify(socket).setLinger(250);
		verifyNoMoreInteractions(socket);
	}

	@Test
	public void shouldNameTheSettingThatTheLibraryRefuses() {

		// arrange

		var withoutLinger = createSocketMock();
		var withoutTimeout = createSocketMock();
		var withoutHighWaterMark = createSocketMock();
		when(withoutLinger.setLinger(anyInt())).thenReturn(false);
		when(withoutTimeout.setSendTimeOut(anyInt())).thenReturn(false);
		when(withoutHighWaterMark.setSndHWM(anyInt())).thenReturn(false);

		// act

		var linger = catchThrowable(() -> ZeroMQUtils.configureSocket(withoutLinger, 0, 5, 7));
		var timeout = catchThrowable(() -> ZeroMQUtils.configureSocket(withoutTimeout, 0, 5, 7));
		var highWaterMark = catchThrowable(() -> ZeroMQUtils.configureSocket(withoutHighWaterMark, 0, 5, 7));

		// assert

		assertThat(linger).isInstanceOf(IllegalStateException.class).hasMessage("failed to set linger");
		assertThat(timeout).isInstanceOf(IllegalStateException.class).hasMessage("failed to set send-timeout-seconds");
		assertThat(highWaterMark).isInstanceOf(IllegalStateException.class).hasMessage("failed to set send-high-water-mark");
	}

	@Test
	public void shouldThrowWhenSocketNull() {

		// act

		var thrown = catchThrowable(() -> ZeroMQUtils.configureSocket(null, 0, null, null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("socket is required");
	}

	@Test
	public void shouldNotOverflowWithTheLongestSendTimeout() {

		// arrange

		try (var context = new ZContext(); var socket = context.createSocket(SocketType.PUSH)) {

			// act

			ZeroMQUtils.configureSocket(socket, 0, 1, Integer.MAX_VALUE);

			// assert

			assertThat(socket.getSendTimeOut()).isEqualTo(Integer.MAX_VALUE);
		}
	}
}
