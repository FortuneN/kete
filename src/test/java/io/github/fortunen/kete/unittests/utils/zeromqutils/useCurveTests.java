package io.github.fortunen.kete.unittests.utils.zeromqutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import org.junit.jupiter.api.Test;
import org.zeromq.SocketType;
import org.zeromq.ZContext;
import org.zeromq.ZMQ;
import org.zeromq.ZMQ.Curve.KeyPair;
import org.zeromq.ZMQ.Socket;

import io.github.fortunen.kete.utils.ZeroMQUtils;

public class useCurveTests {

	private static ZeroMQUtils.CurveKeys createKeys(KeyPair server, KeyPair client) {
		return new ZeroMQUtils.CurveKeys(ZMQ.Curve.z85Decode(server.publicKey), ZMQ.Curve.z85Decode(client.publicKey), ZMQ.Curve.z85Decode(client.secretKey));
	}

	private static Socket createServer(ZContext context, KeyPair server) {

		var socket = context.createSocket(SocketType.PULL);

		socket.setReceiveTimeOut(5000);
		socket.setCurveServer(true);
		socket.setCurvePublicKey(ZMQ.Curve.z85Decode(server.publicKey));
		socket.setCurveSecretKey(ZMQ.Curve.z85Decode(server.secretKey));

		return socket;
	}

	@Test
	public void shouldGiveEachKeyItsPlace() {

		// arrange

		var keys = createKeys(ZMQ.Curve.generateKeyPair(), ZMQ.Curve.generateKeyPair());

		try (var context = new ZContext(); var socket = context.createSocket(SocketType.PUSH)) {

			// act

			ZeroMQUtils.useCurve(socket, keys);

			// assert

			assertThat(socket.getCurveServerKey()).containsExactly(keys.serverKey());
			assertThat(socket.getCurvePublicKey()).containsExactly(keys.publicKey());
			assertThat(socket.getCurveSecretKey()).containsExactly(keys.secretKey());
			assertThat(socket.getMechanism()).isEqualTo(ZMQ.Socket.Mechanism.CURVE);
			assertThat(socket.getCurveServer()).isFalse();
		}
	}

	@Test
	public void shouldReachOnlyTheServerWithTheGivenKey() {

		// arrange

		var server = ZMQ.Curve.generateKeyPair();
		var client = ZMQ.Curve.generateKeyPair();

		try (var context = new ZContext(); var pull = createServer(context, server); var push = context.createSocket(SocketType.PUSH); var strangerPush = context.createSocket(SocketType.PUSH)) {

			var port = pull.bindToRandomPort("tcp://127.0.0.1");
			push.setLinger(0);
			strangerPush.setLinger(0);

			// act

			ZeroMQUtils.useCurve(push, createKeys(server, client));
			ZeroMQUtils.useCurve(strangerPush, createKeys(ZMQ.Curve.generateKeyPair(), client));

			// assert

			strangerPush.connect("tcp://127.0.0.1:" + port);
			strangerPush.send("from a stranger");
			push.connect("tcp://127.0.0.1:" + port);
			push.send("hello");
			assertThat(pull.recvStr()).isEqualTo("hello");
			assertThat(pull.recvStr(ZMQ.DONTWAIT)).isNull();
		}
	}

	@Test
	public void shouldThrowWhenSocketNull() {

		// arrange

		var keys = createKeys(ZMQ.Curve.generateKeyPair(), ZMQ.Curve.generateKeyPair());

		// act

		var thrown = catchThrowable(() -> ZeroMQUtils.useCurve(null, keys));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("socket is required");
	}

	@Test
	public void shouldThrowWhenKeysNull() {

		// arrange

		try (var context = new ZContext(); var socket = context.createSocket(SocketType.PUSH)) {

			// act

			var thrown = catchThrowable(() -> ZeroMQUtils.useCurve(socket, null));

			// assert

			assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("keys is required");
		}
	}
}
