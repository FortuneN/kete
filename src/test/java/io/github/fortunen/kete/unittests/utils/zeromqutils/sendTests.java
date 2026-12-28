package io.github.fortunen.kete.unittests.utils.zeromqutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.zeromq.SocketType;
import org.zeromq.ZContext;
import org.zeromq.ZMQ.Socket;

import io.github.fortunen.kete.utils.ZeroMQUtils;

public class sendTests {

	private static final byte[] BODY = { 0, 1, -1, 127, -128 };

	private static Socket createReceiver(ZContext context, Socket sender) {

		var receiver = context.createSocket(SocketType.PULL);

		receiver.setReceiveTimeOut(5000);
		sender.connect("tcp://127.0.0.1:" + receiver.bindToRandomPort("tcp://127.0.0.1"));

		return receiver;
	}

	@Test
	public void shouldSendTheBodyAlone() {

		// arrange

		try (var context = new ZContext(); var push = context.createSocket(SocketType.PUSH); var pull = createReceiver(context, push)) {

			for (var body : new byte[][] { BODY, new byte[0] }) {

				// act

				ZeroMQUtils.send(push, null, body);

				// assert

				assertThat(pull.recv()).containsExactly(body);
				assertThat(pull.hasReceiveMore()).isFalse();
			}
		}
	}

	@Test
	public void shouldSendTheEnvelopeInFrontOfTheBody() {

		// arrange

		try (var context = new ZContext(); var push = context.createSocket(SocketType.PUSH); var pull = createReceiver(context, push)) {

			for (var envelope : new String[] { "events.login", "\u65E5\u672C \uD83D\uDE00", "" }) {

				// act

				ZeroMQUtils.send(push, envelope, BODY);

				// assert

				assertThat(pull.recv()).containsExactly(envelope.getBytes(StandardCharsets.UTF_8));
				assertThat(pull.hasReceiveMore()).isTrue();
				assertThat(pull.recv()).containsExactly(BODY);
				assertThat(pull.hasReceiveMore()).isFalse();
			}
		}
	}

	@Test
	public void shouldFailWhenNobodyTakesTheMessage() {

		// arrange

		try (var context = new ZContext(); var push = context.createSocket(SocketType.PUSH)) {

			push.setSendTimeOut(0);

			// act

			var withoutEnvelope = catchThrowable(() -> ZeroMQUtils.send(push, null, BODY));
			var withEnvelope = catchThrowable(() -> ZeroMQUtils.send(push, "events", BODY));

			// assert

			assertThat(withoutEnvelope).isInstanceOf(IllegalStateException.class).hasMessage("failed to send message");
			assertThat(withEnvelope).isInstanceOf(IllegalStateException.class).hasMessage("failed to send envelope");
		}
	}

	@Test
	public void shouldFailWhenOnlyTheEnvelopeIsTaken() {

		// arrange

		var socket = mock(Socket.class);
		when(socket.send(any(byte[].class), anyInt())).thenReturn(true);

		// act

		var thrown = catchThrowable(() -> ZeroMQUtils.send(socket, "events", BODY));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("failed to send message");
	}

	@Test
	public void shouldThrowWhenSocketNull() {

		// act

		var thrown = catchThrowable(() -> ZeroMQUtils.send(null, null, BODY));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("socket is required");
	}
}
