package io.github.fortunen.kete.unittests.utils.stomputils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.net.Socket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

import org.apache.activemq.transport.stomp.StompConnection;
import org.apache.activemq.transport.stomp.StompFrame;
import org.apache.activemq.transport.stomp.StompWireFormat;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.StompUtils;

public class sendTests {

	private static final byte[] CONNECT = "CONNECT\n\n\0".getBytes(StandardCharsets.UTF_8);

	private StompConnection connection;
	private ByteArrayOutputStream sentBytes;

	@BeforeEach
	void setUp() throws Exception {

		var socket = mock(Socket.class);

		sentBytes = new ByteArrayOutputStream();
		when(socket.getOutputStream()).thenReturn(sentBytes);

		connection = new StompConnection();
		connection.setVersion("1.2");
		connection.open(socket);
	}

	private String send(String version, String destination, String name, String value) {

		sentBytes.reset();
		connection.setVersion(version);
		StompUtils.send(connection, destination, Map.of(name, value), new byte[0]);

		return sentBytes.toString(StandardCharsets.UTF_8);
	}

	// reads what was sent with the code of the ActiveMQ broker, which refuses frames before CONNECT

	private StompFrame readAsBroker() throws IOException {

		var wireFormat = new StompWireFormat();
		var input = new DataInputStream(new ByteArrayInputStream(sentBytes.toByteArray()));

		wireFormat.setStompVersion("1.2");
		wireFormat.unmarshal(new DataInputStream(new ByteArrayInputStream(CONNECT)));

		var frame = (StompFrame) wireFormat.unmarshal(input);

		assertThat(input.available()).isZero();

		return frame;
	}

	@Test
	public void shouldWriteAStompFrame() {

		// arrange

		var headers = new LinkedHashMap<String, String>();
		headers.put("content-length", "4");
		headers.put("eventtype", "LOGIN");

		// act

		StompUtils.send(connection, "/queue/events", headers, "body".getBytes(StandardCharsets.UTF_8));

		// assert

		assertThat(sentBytes.toString(StandardCharsets.UTF_8)).isEqualTo("SEND\ndestination:/queue/events\ncontent-length:4\neventtype:LOGIN\n\nbody\0");
	}

	@Test
	public void shouldSendBinaryBodiesUnchanged() throws Exception {

		// arrange

		var body = new byte[] { 0, (byte) 0xFF, (byte) 0x80, 10, 13, 0 };

		// act

		StompUtils.send(connection, "/queue/events", Map.of("content-length", "6"), body);

		// assert

		var frame = readAsBroker();
		assertThat(frame.getAction()).isEqualTo("SEND");
		assertThat(frame.getContent()).isEqualTo(body);
		assertThat(body).containsExactly(0, 0xFF, 0x80, 10, 13, 0);
	}

	@Test
	public void shouldSendAnEmptyBody() throws Exception {

		// act

		StompUtils.send(connection, "/queue/events", Map.of("content-length", "0"), new byte[0]);

		// assert

		assertThat(readAsBroker().getContent()).isEmpty();
	}

	@Test
	public void shouldSendAFrameWithoutFurtherHeaders() throws Exception {

		// act

		StompUtils.send(connection, "/queue/events", Map.of(), new byte[] { 'a' });

		// assert

		var frame = readAsBroker();
		assertThat(frame.getHeaders()).isEqualTo(Map.of("destination", "/queue/events"));
		assertThat(frame.getContent()).containsExactly('a');
	}

	@Test
	public void shouldDeliverHeadersToTheBroker() throws Exception {

		// arrange

		var headers = Map.of(
			"content-length", "1",
			"X-Url", "https://keycloak.example:8443/realms/a?b=c&d",
			"X-Name", " \u00DF\u0130\uD83D\uDE00 \"'${realm} ",
			"X-Empty", "");

		// act

		StompUtils.send(connection, "/topic/\u00DF.events", headers, new byte[] { 'a' });

		// assert

		var received = readAsBroker().getHeaders();
		assertThat(received).hasSize(5).containsAllEntriesOf(headers).containsEntry("destination", "/topic/\u00DF.events");
	}

	// STOMP says that the first of repeated headers counts, so a custom header cannot redirect an event

	@Test
	public void shouldNotLetAHeaderReplaceTheDestination() throws Exception {

		// act

		StompUtils.send(connection, "/queue/events", Map.of("destination", "/queue/another"), new byte[] { 'a' });

		// assert

		assertThat(readAsBroker().getHeaders()).isEqualTo(Map.of("destination", "/queue/events"));
	}

	@Test
	public void shouldPassOnThatTheConnectionIsBroken() throws Exception {

		// arrange

		var socket = mock(Socket.class);
		var broken = new SocketException("Connection reset by peer");
		when(socket.getOutputStream()).thenThrow(broken);
		connection.open(socket);

		// act

		var thrown = catchThrowable(() -> StompUtils.send(connection, "/queue/events", Map.of(), new byte[] { 'a' }));

		// assert

		assertThat(thrown).isSameAs(broken);
	}

	@Test
	public void shouldThrowWhenConnectionNull() {

		// act

		var thrown = catchThrowable(() -> StompUtils.send(null, "/queue/events", Map.of(), new byte[] { 'a' }));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("connection is required");
	}

	@Test
	public void shouldThrowWhenHeadersNull() {

		// act

		var thrown = catchThrowable(() -> StompUtils.send(connection, "/queue/events", null, new byte[] { 'a' }));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("headers is required");
		assertThat(sentBytes.size()).isZero();
	}

	@Test
	public void shouldThrowWhenBodyNull() {

		// act

		var thrown = catchThrowable(() -> StompUtils.send(connection, "/queue/events", Map.of(), null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("body is required");
		assertThat(sentBytes.size()).isZero();
	}

	@Test
	public void shouldDeliverEveryCharacterOfAHeaderToTheBroker() throws Exception {

		// arrange

		var headers = Map.of(
			"X-Path", "C:\\new\\r\u00F6al\\",
			"X-Text", "a:1\r\nX-Forged:b\n",
			"X-Share", "\\\\server\\share");

		// act

		StompUtils.send(connection, "/queue/a\\b\nc", headers, new byte[] { 'a' });

		// assert

		var received = readAsBroker().getHeaders();
		assertThat(received).hasSize(4).containsAllEntriesOf(headers).containsEntry("destination", "/queue/a\\b\nc");
	}

	@Test
	public void shouldEscapeAsTheVersionOfTheBrokerWants() {

		// act & assert - 1.1 has no escape for a carriage return, and 1.0 has none at all

		assertThat(send("1.2", "/queue/a:1", "h:n", "a\\b\r\nc:d")).isEqualTo("SEND\ndestination:/queue/a\\c1\nh\\cn:a\\\\b\\r\\nc\\cd\n\n\0");
		assertThat(send("1.1", "/queue/a:1", "h:n", "a\\b\r\nc:d")).isEqualTo("SEND\ndestination:/queue/a\\c1\nh\\cn:a\\\\b\r\\nc\\cd\n\n\0");
		assertThat(send("1.0", "/queue/a\\b:1", "h", "a\\b:c")).isEqualTo("SEND\ndestination:/queue/a\\b:1\nh:a\\b:c\n\n\0");
	}

	// Artemis drops a colon that is not escaped, and refuses a backslash that is not: whoever has escaped the settings by hand still gets the same

	@Test
	public void shouldNotEscapeTwice() {

		for (var escapedByHand : new String[] { "DOMAIN\\\\alice", "https\\c//api.example\\c8443/", "a\\\\\\cb", "line 1\\nline 2\\r", "\\\\\\\\", "\\c" }) {

			// act

			var sent = send("1.2", "/queue/" + escapedByHand, "h", escapedByHand);

			// assert

			assertThat(sent).isEqualTo("SEND\ndestination:/queue/" + escapedByHand + "\nh:" + escapedByHand + "\n\n\0");
		}
	}

	// with doubled backslashes only, the rest still needs escaping

	@Test
	public void shouldEscapeTheRestWhenOnlyTheBackslashesAreEscapedByHand() {

		// act

		var sent = send("1.2", "/queue/a", "h", "C:\\\\new\nD:\\\\");

		// assert

		assertThat(sent).isEqualTo("SEND\ndestination:/queue/a\nh:C\\c\\\\new\\nD\\c\\\\\n\n\0");
	}

	@Test
	public void shouldEscapeABackslashThatStartsNoEscapeSequence() {

		for (var value : Map.of("DOMAIN\\bob", "DOMAIN\\\\bob", "C:\\new", "C\\c\\\\new", "a\\", "a\\\\", "a\\\\b\\c:", "a\\\\\\\\b\\\\c\\c", "\\c\\x", "\\\\c\\\\x").entrySet()) {

			// act

			var sent = send("1.2", "/queue/a", "h", value.getKey());

			// assert

			assertThat(sent).isEqualTo("SEND\ndestination:/queue/a\nh:" + value.getValue() + "\n\n\0");
		}
	}
}
