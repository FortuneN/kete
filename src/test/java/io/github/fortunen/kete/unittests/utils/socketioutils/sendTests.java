package io.github.fortunen.kete.unittests.utils.socketioutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.time.Duration;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.testutils.FakeSocketioServer;
import io.github.fortunen.kete.utils.SocketIOUtils;
import io.socket.client.IO;
import io.socket.client.Socket;

public class sendTests {

	private static final String EVENT = "42";
	private static final String CONNECT = "40";

	private static Socket connect(FakeSocketioServer server) throws Exception {

		var options = new IO.Options();
		options.forceNew = true;
		options.reconnection = false;

		var socket = IO.socket(URI.create(server.getUrl()), options);
		SocketIOUtils.connect(socket, 5);
		assertThat(server.takePacket()).isEqualTo(CONNECT);

		return socket;
	}

	private static JSONArray parse(String packet) {
		assertThat(packet).startsWith(EVENT);
		return new JSONArray(packet.substring(EVENT.length()));
	}

	private static Socket createConnectedMock() {

		var socket = mock(Socket.class);

		when(socket.connected()).thenReturn(true);

		return socket;
	}

	@Test
	public void shouldSendJsonAsAnObject() throws Exception {

		// arrange

		var body = "{\"id\":\"evt-001\",\"time\":1700000000000,\"name\":\"\u65E5\u672C \\\"x\\\"\",\"details\":{\"a\":[1,null,true]}}";

		try (var server = new FakeSocketioServer()) {

			var socket = connect(server);

			for (var contentType : new String[] { "application/json", "application/json; charset=utf-8", "application/cloudevents+json" }) {

				// act

				SocketIOUtils.send(socket, "keycloak \"event\"", contentType, body);

				// assert

				var event = parse(server.takePacket());
				assertThat(event.length()).isEqualTo(2);
				assertThat(event.getString(0)).isEqualTo("keycloak \"event\"");
				assertThat(event.getJSONObject(1).similar(new JSONObject(body))).as(event.toString()).isTrue();
			}

			socket.close();
		}
	}

	@Test
	public void shouldSendAnythingElseAsText() throws Exception {

		// arrange

		try (var server = new FakeSocketioServer()) {

			var socket = connect(server);

			for (var body : new String[] { "<event>\u65E5\u672C</event>", "{\"id\":\"evt-001\"}", "" }) {

				// act

				SocketIOUtils.send(socket, "event", "application/xml", body);

				// assert

				var event = parse(server.takePacket());
				assertThat(event.length()).isEqualTo(2);
				assertThat(event.getString(0)).isEqualTo("event");
				assertThat(event.get(1)).isEqualTo(body);
			}

			socket.close();
		}
	}

	@Test
	public void shouldFailAfterTheServerHungUp() throws Exception {

		// arrange

		try (var server = new FakeSocketioServer()) {

			var socket = connect(server);
			server.hangUp();
			await().atMost(Duration.ofSeconds(5)).until(() -> !socket.connected());

			// act

			var thrown = catchThrowable(() -> SocketIOUtils.send(socket, "event", "application/json", "{}"));

			// assert

			assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("socket is not connected");
			socket.close();
		}
	}

	@Test
	public void shouldNotLeaveTheEventInTheBufferOfADisconnectedSocket() {

		// arrange

		var socket = mock(Socket.class);

		// act

		var thrown = catchThrowable(() -> SocketIOUtils.send(socket, "event", "text/plain", "body"));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("socket is not connected");
		verify(socket, never()).emit(anyString(), any(Object[].class));
	}

	@Test
	public void shouldRejectJsonThatCannotBeRead() {

		for (var body : new String[] { "", "hello", "{\"id\":", "[1]" }) {

			// arrange

			var socket = createConnectedMock();

			// act

			var thrown = catchThrowable(() -> SocketIOUtils.send(socket, "event", "application/json", body));

			// assert

			assertThat(thrown).as(body).isInstanceOf(JSONException.class);
			verify(socket, never()).emit(anyString(), any(Object[].class));
		}
	}

	@Test
	public void shouldPassOnThatANameIsReserved() throws Exception {

		// arrange

		try (var server = new FakeSocketioServer()) {

			var socket = connect(server);

			// act

			var thrown = catchThrowable(() -> SocketIOUtils.send(socket, "disconnect", "text/plain", "body"));

			// assert

			assertThat(thrown).isInstanceOf(RuntimeException.class).hasMessageContaining("disconnect");
			socket.close();
		}
	}

	@Test
	public void shouldThrowWhenSocketNull() {

		// act

		var thrown = catchThrowable(() -> SocketIOUtils.send(null, "event", "application/json", "{}"));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("socket is required");
	}

	@Test
	public void shouldThrowWhenContentTypeNull() {

		// act

		var thrown = catchThrowable(() -> SocketIOUtils.send(createConnectedMock(), "event", null, "{}"));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("contentType is required");
	}
}
