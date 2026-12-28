package io.github.fortunen.kete.unittests.utils.stomputils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import org.apache.activemq.transport.stomp.StompConnection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.StompUtils;

public class connectTests {

	private StompConnection connection;
	private ByteArrayOutputStream sentBytes;

	private void answer(String answer) throws Exception {

		var socket = mock(Socket.class);

		when(socket.getOutputStream()).thenReturn(sentBytes);
		when(socket.getInputStream()).thenReturn(new ByteArrayInputStream(answer.getBytes(StandardCharsets.UTF_8)));
		connection.open(socket);
	}

	@BeforeEach
	void setUp() {
		connection = new StompConnection();
		sentBytes = new ByteArrayOutputStream();
	}

	@Test
	public void shouldSendTheHeadersAndRememberTheVersionOfTheBroker() throws Exception {

		for (var version : new String[] { "1.0", "1.1", "1.2" }) {

			// arrange

			sentBytes.reset();
			answer("CONNECTED\nserver:broker\nversion:" + version + "\n\n\0");

			// act

			StompUtils.connect(connection, new HashMap<>(Map.of("login", "DOMAIN\\alice")));

			// assert - STOMP does not escape the headers of this one frame

			assertThat(sentBytes.toString(StandardCharsets.UTF_8)).startsWith("CONNECT\nlogin:DOMAIN\\alice\n\n").endsWith("\0");
			assertThat(connection.getVersion()).isEqualTo(version);
		}
	}

	@Test
	public void shouldTakeABrokerThatNamesNoVersionForTheFirstOne() throws Exception {

		// arrange

		answer("CONNECTED\nsession:1\n\n\0");
		connection.setVersion("1.2");

		// act

		StompUtils.connect(connection, new HashMap<>());

		// assert

		assertThat(connection.getVersion()).isEqualTo("1.0");
	}

	@Test
	public void shouldSayWhyTheBrokerRefuses() throws Exception {

		for (var refusal : Map.of(
			"ERROR\nmessage:Bad CONNECT\n\nnon-UTF-8 login\0", "ERROR : Bad CONNECT : non-UTF-8 login",
			"ERROR\nmessage:Bad CONNECT\n\n\0", "ERROR : Bad CONNECT",
			"ERROR\nversion:1.2\n\nVirtual host 'events' access denied\0", "ERROR : Virtual host 'events' access denied",
			"ERROR\nmessage:User name [alice] or password is invalid.\n\n\r\njava.lang.SecurityException: invalid\r\n\tat org.apache.activemq\n\0", "ERROR : User name [alice] or password is invalid. : java.lang.SecurityException: invalid",
			"ERROR\nmessage:access denied\n\naccess denied\0", "ERROR : access denied",
			"ERROR\n\n\0", "ERROR",
			"RECEIPT\nmessage:a\n\nb\0", "RECEIPT"
		).entrySet()) {

			// arrange

			answer(refusal.getKey());

			// act

			var thrown = catchThrowable(() -> StompUtils.connect(connection, new HashMap<>()));

			// assert

			assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("STOMP connection refused: " + refusal.getValue());
		}
	}

	@Test
	public void shouldPassOnThatTheBrokerHasHungUp() throws Exception {

		// arrange

		answer("");

		// act

		var thrown = catchThrowable(() -> StompUtils.connect(connection, new HashMap<>()));

		// assert

		assertThat(thrown).isInstanceOf(EOFException.class);
	}

	@Test
	public void shouldThrowWhenAnArgumentIsNull() {

		// act

		var withoutConnection = catchThrowable(() -> StompUtils.connect(null, new HashMap<>()));
		var withoutHeaders = catchThrowable(() -> StompUtils.connect(connection, null));

		// assert

		assertThat(withoutConnection).isInstanceOf(IllegalStateException.class).hasMessage("connection is required");
		assertThat(withoutHeaders).isInstanceOf(IllegalStateException.class).hasMessage("headers is required");
	}
}
