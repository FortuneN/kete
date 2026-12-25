package io.github.fortunen.kete.unittests.destinations.stompdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.AdditionalMatchers.aryEq;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;

import org.apache.activemq.transport.stomp.StompConnection;
import org.apache.activemq.transport.stomp.StompFrame;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.destinations.stomp.StompDestination;
import io.github.fortunen.kete.utils.ValidationUtils;

public class sendTests {

	private static StompDestination destination;

	@BeforeAll
	static void setUp() {
		destination = new StompDestination();
	}

	@AfterAll
	static void tearDown() {
		ValidationUtils.tryClose(destination, "destination");
	}

	@Test
	public void shouldSendToDestination() throws Exception {

		// arrange

		var connection = mock(StompConnection.class);
		destination.setConnection(connection);
		destination.setDestination("/queue/test");
		destination.setDestinationTemplated(false);
		destination.setReceiptEnabled(false);
		destination.setCustomHeadersEntrySet(Set.of());

		var body = "test-body".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("test-realm", "evt-001", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		destination.doSend(message);

		// assert

		verify(connection).sendFrame(argThat(frame -> frame.startsWith("SEND\ndestination:/queue/test\n") && frame.contains("content-type:application/json\n") && frame.contains("content-length:9\n") && frame.endsWith("\n\n")), aryEq(Arrays.copyOf(body, body.length + 1)));
	}

	@Test
	public void shouldSendWithTemplatedDestination() throws Exception {

		// arrange

		var connection = mock(StompConnection.class);
		destination.setConnection(connection);
		destination.setDestination("/queue/${realmLowerCase}");
		destination.setDestinationTemplated(true);
		destination.setReceiptEnabled(false);
		destination.setCustomHeadersEntrySet(Set.of());

		var body = "test-body".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("my-realm", "evt-002", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		destination.doSend(message);

		// assert

		verify(connection).sendFrame(argThat(frame -> frame.startsWith("SEND\ndestination:/queue/my-realm\n")), aryEq(Arrays.copyOf(body, body.length + 1)));
	}

	@Test
	public void shouldSendBinaryBodyUnchanged() throws Exception {

		// arrange

		var connection = mock(StompConnection.class);
		destination.setConnection(connection);
		destination.setDestination("/queue/test");
		destination.setDestinationTemplated(false);
		destination.setReceiptEnabled(false);
		destination.setCustomHeadersEntrySet(Set.of());

		var body = new byte[] { 0, (byte) 0xFF, (byte) 0x80, 10, 13, 0 };
		var message = new EventMessage("test-realm", "evt-003", body, "LOGIN", "application/x-protobuf", null, Constants.EVENT, null, null);

		// act

		destination.doSend(message);

		// assert

		verify(connection).sendFrame(argThat(frame -> frame.contains("content-length:6\n") && frame.contains("content-type:application/x-protobuf\n")), aryEq(new byte[] { 0, (byte) 0xFF, (byte) 0x80, 10, 13, 0, 0 }));
	}

	@Test
	public void shouldThrowWhenMessageIsNull() {

		// act

		var thrown = catchThrowable(() -> destination.doSend(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class);
		assertThat(thrown.getMessage()).isEqualTo("message is required");
	}

	@Test
	public void shouldAskForAndAwaitReceiptOnlyWhenEnabled() throws Exception {

		// arrange

		var connection = mock(StompConnection.class);
		when(connection.receive()).thenReturn(new StompFrame("RECEIPT", Map.of("receipt-id", "evt-004")));
		destination.setConnection(connection);
		destination.setDestination("/queue/test");
		destination.setDestinationTemplated(false);
		destination.setCustomHeadersEntrySet(Set.of());

		var message = new EventMessage("test-realm", "evt-004", new byte[] { 1 }, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act & assert

		destination.setReceiptEnabled(false);
		destination.doSend(message);

		verify(connection).sendFrame(argThat(frame -> !frame.contains("receipt")), any());
		verify(connection, never()).receive();

		// act & assert

		destination.setReceiptEnabled(true);
		destination.doSend(message);

		verify(connection).sendFrame(argThat(frame -> frame.contains("\nreceipt:evt-004\n")), any());
		verify(connection).receive();
	}

	@Test
	public void shouldThrowWhenBrokerAnswersWithoutReceipt() throws Exception {

		// arrange

		var connection = mock(StompConnection.class);
		when(connection.receive()).thenReturn(new StompFrame("ERROR"));
		destination.setConnection(connection);
		destination.setDestination("/queue/test");
		destination.setDestinationTemplated(false);
		destination.setReceiptEnabled(true);
		destination.setCustomHeadersEntrySet(Set.of());

		var message = new EventMessage("test-realm", "evt-005", new byte[] { 1 }, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		var thrown = catchThrowable(() -> destination.doSend(message));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("STOMP receipt failed: ERROR");
	}

	@Test
	public void shouldSendCustomHeaders() throws Exception {

		// arrange

		var connection = mock(StompConnection.class);
		destination.setConnection(connection);
		destination.setDestination("/queue/test");
		destination.setDestinationTemplated(false);
		destination.setReceiptEnabled(false);
		destination.setCustomHeadersEntrySet(Set.of(Map.entry("x-source", "keycloak")));

		var body = "test-body".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("test-realm", "evt-001", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		destination.doSend(message);

		// assert

		verify(connection).sendFrame(argThat(frame -> frame.contains("x-source:keycloak\n") && frame.contains("content-type:application/json\n")), any());
	}
}
