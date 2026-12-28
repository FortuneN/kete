package io.github.fortunen.kete.unittests.destinations.natsdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.destinations.nats.NatsDestination;
import io.github.fortunen.kete.utils.NatsUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import io.nats.client.Connection;
import io.nats.client.impl.Headers;

public class sendTests {

	private NatsDestination destination;

	@BeforeEach
	void setUp() {
		destination = new NatsDestination();
	}

	@AfterEach
	void tearDown() {
		ValidationUtils.tryClose(destination, "destination");
	}

	@Test
	public void shouldSendMessageWithCorrectSubjectAndBody() {

		// arrange

		var connection = mock(Connection.class);
		destination.setConnection(connection);
		destination.setSubject("test-subject");
		destination.setSubjectTemplated(false);
		destination.setStaticHeaders(new Headers());

		var body = "test-body".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("test-realm", "evt-001", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		destination.doSend(message);

		// assert

		verify(connection).publish(eq("test-subject"), any(Headers.class), eq(body));
	}

	@Test
	public void shouldSendMessageWithTemplatedSubject() {

		// arrange

		var connection = mock(Connection.class);
		destination.setConnection(connection);
		destination.setSubject("events.${realmLowerCase}");
		destination.setSubjectTemplated(true);
		destination.setStaticHeaders(new Headers());

		var body = "test-body".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("my-realm", "evt-002", body, "LOGOUT", "application/json", null, Constants.EVENT, null, null);

		// act

		destination.doSend(message);

		// assert

		verify(connection).publish(eq("events.my-realm"), any(Headers.class), eq(body));
	}

	@Test
	public void shouldSendMessageWithCustomHeaders() {

		// arrange

		var connection = mock(Connection.class);
		destination.setConnection(connection);
		destination.setSubject("test-subject");
		destination.setSubjectTemplated(false);
		destination.setStaticHeaders(NatsUtils.createStaticHeaders(Set.of(Map.entry("x-custom", "custom-value"))));

		var body = "test-body".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("test-realm", "evt-003", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		destination.doSend(message);

		// assert

		verify(connection).publish(eq("test-subject"), any(Headers.class), eq(body));
	}

	@Test
	public void shouldThrowWhenMessageIsNull() {

		// act

		var thrown = catchThrowable(() -> destination.doSend(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class);
		assertThat(thrown.getMessage()).isEqualTo("message is required");
	}
}
