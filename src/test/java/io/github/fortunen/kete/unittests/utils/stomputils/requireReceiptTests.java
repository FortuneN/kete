package io.github.fortunen.kete.unittests.utils.stomputils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;

import org.apache.activemq.transport.stomp.StompConnection;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.StompUtils;

public class requireReceiptTests {

	private static final String RECEIPT = "RECEIPT\nreceipt-id:evt-001\n\n\0";

	private static StompConnection createConnection(String answer) throws IOException {

		var socket = mock(Socket.class);
		var connection = new StompConnection();

		when(socket.getInputStream()).thenReturn(new ByteArrayInputStream(answer.getBytes(StandardCharsets.UTF_8)));
		connection.open(socket);

		return connection;
	}

	@Test
	public void shouldAcceptAReceipt() throws Exception {

		// arrange

		var connection = createConnection(RECEIPT);

		// act & assert

		assertThatCode(() -> StompUtils.requireReceipt(connection)).doesNotThrowAnyException();
	}

	// KETE asks for heart-beats, and brokers end their frames with a line break or without one

	@Test
	public void shouldSkipTheHeartBeatsBeforeAReceipt() throws Exception {

		// arrange

		var connection = createConnection("\n\r\n\n" + RECEIPT + "\n" + RECEIPT);

		// act & assert

		assertThatCode(() -> StompUtils.requireReceipt(connection)).doesNotThrowAnyException();
		assertThatCode(() -> StompUtils.requireReceipt(connection)).doesNotThrowAnyException();
	}

	@Test
	public void shouldTakeOneReceiptForEachEvent() throws Exception {

		// arrange

		var connection = createConnection(RECEIPT + "ERROR\nmessage:queue is full\n\n\0");

		// act

		StompUtils.requireReceipt(connection);

		var thrown = catchThrowable(() -> StompUtils.requireReceipt(connection));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("STOMP receipt failed: ERROR : queue is full");
	}

	@Test
	public void shouldNotTakeAnotherFrameForAReceipt() throws Exception {

		// arrange - the word RECEIPT in the frame does not make it one

		var connection = createConnection("MESSAGE\nsubscription:RECEIPT\n\nRECEIPT\0");

		// act

		var thrown = catchThrowable(() -> StompUtils.requireReceipt(connection));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("STOMP receipt failed: MESSAGE");
	}

	@Test
	public void shouldPassOnThatTheBrokerHasHungUp() throws Exception {

		// arrange

		var connection = createConnection("RECEIPT\nreceipt-id:evt-001\n");

		// act

		var thrown = catchThrowable(() -> StompUtils.requireReceipt(connection));

		// assert

		assertThat(thrown).isInstanceOf(EOFException.class);
	}

	@Test
	public void shouldPassOnThatTheBrokerDoesNotAnswer() throws Exception {

		// arrange

		var connection = mock(StompConnection.class);
		var timeout = new SocketTimeoutException("Read timed out");
		when(connection.receive()).thenThrow(timeout);

		// act

		var thrown = catchThrowable(() -> StompUtils.requireReceipt(connection));

		// assert

		assertThat(thrown).isSameAs(timeout);
	}

	@Test
	public void shouldThrowWhenConnectionNull() {

		// act

		var thrown = catchThrowable(() -> StompUtils.requireReceipt(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("connection is required");
	}
}
