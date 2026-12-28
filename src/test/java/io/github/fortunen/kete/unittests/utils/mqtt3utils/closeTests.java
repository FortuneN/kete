package io.github.fortunen.kete.unittests.utils.mqtt3utils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.awaitility.Awaitility.await;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.time.Duration;

import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;

import io.github.fortunen.kete.testutils.FakeMqttServer;
import io.github.fortunen.kete.testutils.SilentServer;
import io.github.fortunen.kete.utils.Mqtt3Utils;

public class closeTests {

	private static MqttConnectOptions createOptions() {

		var options = new MqttConnectOptions();
		options.setAutomaticReconnect(true);

		return options;
	}

	private static int reasonCodeOf(Throwable thrown) {
		assertThat(thrown).isInstanceOf(MqttException.class);
		return ((MqttException) thrown).getReasonCode();
	}

	@Test
	public void shouldLogOutAndEndTheConnection() throws Exception {

		// arrange

		var log = mock(Logger.class);

		try (var server = new FakeMqttServer(FakeMqttServer.ACCEPTED_MQTT3)) {

			var client = Mqtt3Utils.createClient(server.getUrl(), "kete-1");
			client.connect(createOptions());

			// act

			Mqtt3Utils.close(client, log);

			// assert - without the DISCONNECT packet the broker takes the client for a dead one

			assertThat(server.takePacket().type()).isEqualTo(FakeMqttServer.CONNECT);
			assertThat(server.takePacket().type()).isEqualTo(FakeMqttServer.DISCONNECT);
			assertThat(server.takePacket()).isSameAs(FakeMqttServer.END_OF_CONNECTION);
			assertThat(reasonCodeOf(catchThrowable(() -> client.connect(createOptions())))).isEqualTo(MqttException.REASON_CODE_CLIENT_CLOSED);
			verifyNoInteractions(log);
		}
	}

	// the client gives up waiting for a broker that never answers, but the attempt itself goes on

	@Test
	public void shouldDropAnUnfinishedConnectionAttempt() throws Exception {

		// arrange

		var log = mock(Logger.class);

		try (var server = new SilentServer()) {

			var client = Mqtt3Utils.createClient("tcp://127.0.0.1:" + server.getPort(), "kete-1");
			client.setTimeToWait(300);
			assertThat(reasonCodeOf(catchThrowable(() -> client.connect(createOptions())))).isEqualTo(MqttException.REASON_CODE_CLIENT_TIMEOUT);
			await().atMost(Duration.ofSeconds(10)).until(() -> server.getOpenConnections() == 1);

			// act

			Mqtt3Utils.close(client, log);

			// assert

			await().atMost(Duration.ofSeconds(10)).until(() -> server.getOpenConnections() == 0);
			assertThat(reasonCodeOf(catchThrowable(() -> client.connect(createOptions())))).isEqualTo(MqttException.REASON_CODE_CLIENT_CLOSED);
			verifyNoInteractions(log);
		}
	}

	@Test
	public void shouldCloseAClientThatHasLostItsConnection() throws Exception {

		// arrange

		var log = mock(Logger.class);

		try (var server = new FakeMqttServer(FakeMqttServer.ACCEPTED_MQTT3)) {

			var client = Mqtt3Utils.createClient(server.getUrl(), "kete-1");
			client.connect(createOptions());
			server.dropConnections();
			await().atMost(Duration.ofSeconds(10)).until(() -> !client.isConnected());

			// act

			Mqtt3Utils.close(client, log);

			// assert - a client that is still tidying up closes itself afterwards

			await().atMost(Duration.ofSeconds(10)).until(() -> reasonCodeOf(catchThrowable(() -> client.connect(createOptions()))) == MqttException.REASON_CODE_CLIENT_CLOSED);
			verifyNoInteractions(log);
		}
	}

	@Test
	public void shouldCloseAClientThatWasNeverConnected() {

		// arrange

		var log = mock(Logger.class);
		var client = Mqtt3Utils.createClient("tcp://broker.example:1883", "kete-1");

		// act

		Mqtt3Utils.close(client, log);

		// assert

		assertThat(reasonCodeOf(catchThrowable(() -> client.connect(createOptions())))).isEqualTo(MqttException.REASON_CODE_CLIENT_CLOSED);
		verifyNoInteractions(log);
	}

	@Test
	public void shouldSendTheDisconnectPacketOnlyWhenConnected() throws Exception {

		for (var connected : new boolean[] { true, false }) {

			// arrange

			var log = mock(Logger.class);
			var client = mock(MqttClient.class);
			when(client.isConnected()).thenReturn(connected);

			// act

			Mqtt3Utils.close(client, log);

			// assert - a limit of zero would wait until the keep-alive runs out

			var inOrder = inOrder(client);
			inOrder.verify(client).disconnectForcibly(0, 1000, connected);
			inOrder.verify(client).close(true);
			verifyNoInteractions(log);
		}
	}

	@Test
	public void shouldStillCloseWhenDisconnectingFails() throws Exception {

		// arrange

		var log = mock(Logger.class);
		var client = mock(MqttClient.class);
		doThrow(new IllegalStateException("no network")).when(client).disconnectForcibly(0, 1000, false);

		// act

		Mqtt3Utils.close(client, log);

		// assert

		verify(client).close(true);
		verify(log).warn("Failed to disconnect MQTT3 client: {}", "no network");
		verifyNoMoreInteractions(log);
	}

	@Test
	public void shouldOnlyReportThatClosingFails() throws Exception {

		// arrange

		var log = mock(Logger.class);
		var client = mock(MqttClient.class);
		doThrow(new IllegalStateException("still connecting")).when(client).close(true);

		// act

		Mqtt3Utils.close(client, log);

		// assert

		verify(log).warn("Failed to close MQTT3 client: {}", "still connecting");
		verifyNoMoreInteractions(log);
	}

	@Test
	public void shouldDoNothingWithoutAClient() {

		// arrange

		var log = mock(Logger.class);

		// act

		Mqtt3Utils.close(null, log);

		// assert

		verifyNoInteractions(log);
	}

	@Test
	public void shouldThrowWhenLogNull() {

		// arrange

		var client = mock(MqttClient.class);

		// act

		var thrown = catchThrowable(() -> Mqtt3Utils.close(client, null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("log is required");
		verifyNoInteractions(client);
	}
}
