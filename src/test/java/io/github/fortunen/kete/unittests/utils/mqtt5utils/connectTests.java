package io.github.fortunen.kete.unittests.utils.mqtt5utils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

import org.eclipse.paho.mqttv5.client.MqttClient;
import org.eclipse.paho.mqttv5.client.MqttClientException;
import org.eclipse.paho.mqttv5.client.MqttConnectionOptions;
import org.eclipse.paho.mqttv5.common.MqttException;
import org.eclipse.paho.mqttv5.common.packet.MqttReturnCode;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.testutils.FakeMqttServer;
import io.github.fortunen.kete.utils.Mqtt5Utils;
import io.github.fortunen.kete.utils.MqttUtils;

public class connectTests {

	private static final byte VERSION_5 = 5;
	private static final byte PASSWORD_FLAG = 0x40;
	private static final byte USERNAME_FLAG = (byte) 0x80;
	private static final byte RECEIVE_MAXIMUM_LENGTH = 3;
	private static final byte RECEIVE_MAXIMUM = 0x21;

	private static void putText(ByteBuffer buffer, String text) {

		var bytes = text.getBytes(StandardCharsets.UTF_8);

		buffer.putShort((short) bytes.length).put(bytes);
	}

	private static MqttConnectionOptions createOptions(boolean cleanSession, String username, String password) {
		return Mqtt5Utils.createConnectOptions(new MqttUtils.Settings("127.0.0.1", "tcp", "tcp://", 1883, "", "events", 1, false, "kete", cleanSession, true, 5, 15, true, 10, username, password), TlsMaterial.builder().build());
	}

	@Test
	public void shouldLogInWithTheOptions() throws Exception {

		// arrange

		var expected = ByteBuffer.allocate(100);
		putText(expected, "MQTT");
		expected.put(VERSION_5).put((byte) (USERNAME_FLAG | PASSWORD_FLAG)).putShort((short) 15);
		expected.put(RECEIVE_MAXIMUM_LENGTH).put(RECEIVE_MAXIMUM).putShort((short) 10);
		putText(expected, "kete-1");
		putText(expected, "\u00DFlice");
		putText(expected, "s\u00E9cret");

		try (var server = new FakeMqttServer(FakeMqttServer.ACCEPTED_MQTT5)) {

			var client = Mqtt5Utils.createClient(server.getUrl(), "kete-1");

			// act

			Mqtt5Utils.connect(client, createOptions(false, "\u00DFlice", "s\u00E9cret"), 5);

			// assert

			var packet = server.takePacket();
			assertThat(packet.type()).isEqualTo(FakeMqttServer.CONNECT);
			assertThat(ByteBuffer.wrap(packet.content())).isEqualTo(expected.flip());
			assertThat(client.isConnected()).isTrue();
			assertThat(client.getTimeToWait()).isEqualTo(-1);

			// cleanup

			client.disconnectForcibly(0, 1, false);
			client.close();
		}
	}

	@Test
	public void shouldPassOnTheRefusalOfTheBroker() throws Exception {

		// arrange

		try (var server = new FakeMqttServer(FakeMqttServer.NOT_AUTHORIZED_MQTT5)) {

			var client = Mqtt5Utils.createClient(server.getUrl(), "kete-1");

			// act

			var thrown = catchThrowable(() -> Mqtt5Utils.connect(client, createOptions(true, "alice", "wrong"), 5));

			// assert

			assertThat(thrown).isInstanceOf(MqttException.class);
			assertThat(((MqttException) thrown).getReasonCode()).isEqualTo(MqttReturnCode.RETURN_CODE_NOT_AUTHORIZED);
			assertThat(client.isConnected()).isFalse();

			// cleanup

			client.disconnectForcibly(0, 1, false);
			client.close();
		}
	}

	@Test
	public void shouldPassOnThatTheBrokerHasHungUp() throws Exception {

		// arrange

		try (var server = new FakeMqttServer()) {

			var client = Mqtt5Utils.createClient(server.getUrl(), "kete-1");

			// act

			var thrown = catchThrowable(() -> Mqtt5Utils.connect(client, createOptions(true, "", ""), 5));

			// assert

			assertThat(thrown).isInstanceOf(MqttException.class);
			assertThat(((MqttException) thrown).getReasonCode()).isEqualTo(MqttClientException.REASON_CODE_CONNECTION_LOST);
			assertThat(client.isConnected()).isFalse();

			// cleanup

			client.disconnectForcibly(0, 1, false);
			client.close();
		}
	}

	// TCP connect, TLS handshake and the answer of the broker may each take the configured time. The limit has to be gone afterwards:
	// it would count for every event that is sent later

	@Test
	public void shouldLimitTheWaitOnlyWhileConnecting() throws Exception {

		// arrange

		var client = mock(MqttClient.class);
		var options = new MqttConnectionOptions();

		// act

		Mqtt5Utils.connect(client, options, 10);

		// assert

		var inOrder = inOrder(client);
		inOrder.verify(client).setTimeToWait(30_000);
		inOrder.verify(client).connect(options);
		inOrder.verify(client).setTimeToWait(-1);
		inOrder.verifyNoMoreInteractions();
	}

	@Test
	public void shouldWaitWithoutALimitWhenTheTimeoutIsZero() throws Exception {

		// arrange

		var client = mock(MqttClient.class);
		var options = new MqttConnectionOptions();

		// act

		Mqtt5Utils.connect(client, options, 0);

		// assert

		var inOrder = inOrder(client);
		inOrder.verify(client).setTimeToWait(0);
		inOrder.verify(client).connect(options);
	}

	@Test
	public void shouldPassOnTheExceptionOfTheClient() throws Exception {

		// arrange

		var client = mock(MqttClient.class);
		var options = new MqttConnectionOptions();
		var timeout = new MqttException(MqttClientException.REASON_CODE_CLIENT_TIMEOUT);
		doThrow(timeout).when(client).connect(options);

		// act

		var thrown = catchThrowable(() -> Mqtt5Utils.connect(client, options, 10));

		// assert

		assertThat(thrown).isSameAs(timeout);
	}

	@Test
	public void shouldThrowWhenClientNull() {

		// act

		var thrown = catchThrowable(() -> Mqtt5Utils.connect(null, new MqttConnectionOptions(), 10));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("client is required");
	}
}
