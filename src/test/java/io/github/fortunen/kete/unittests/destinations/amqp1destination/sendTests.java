package io.github.fortunen.kete.unittests.destinations.amqp1destination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;

import jakarta.jms.BytesMessage;
import jakarta.jms.JMSException;
import jakarta.jms.MessageProducer;
import jakarta.jms.Queue;
import jakarta.jms.Session;
import jakarta.jms.Topic;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.destinations.amqp1.Amqp1Destination;
import io.github.fortunen.kete.utils.ValidationUtils;

public class sendTests {

	private static Amqp1Destination destination;

	@BeforeAll
	static void setUp() {
		destination = new Amqp1Destination();
	}

	@AfterAll
	static void tearDown() {
		ValidationUtils.tryClose(destination, "destination");
	}

	@Test
	public void shouldSendToQueueDestination() throws Exception {

		// arrange

		var session = mock(Session.class);
		var producer = mock(MessageProducer.class);
		var jmsDestination = mock(Queue.class);
		var bytesMessage = mock(BytesMessage.class);
		when(session.createBytesMessage()).thenReturn(bytesMessage);

		destination.setSession(session);
		destination.setProducer(producer);
		destination.setJmsDestination(jmsDestination);
		destination.setQueueOrTopicName("test-queue");
		destination.setDestinationIsQueue(true);
		destination.setQueueOrTopicNameTemplated(false);
		destination.setCustomHeadersEntrySet(Set.of());

		var body = "test-body".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("test-realm", "evt-001", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		destination.doSend(message);

		// assert

		verify(session).createBytesMessage();
		verify(bytesMessage).writeBytes(body);
		verify(producer).send(eq(jmsDestination), eq(bytesMessage));
	}

	@Test
	public void shouldSetStandardHeaders() throws Exception {

		// arrange

		var session = mock(Session.class);
		var producer = mock(MessageProducer.class);
		var jmsDestination = mock(Queue.class);
		var bytesMessage = mock(BytesMessage.class);
		when(session.createBytesMessage()).thenReturn(bytesMessage);

		destination.setSession(session);
		destination.setProducer(producer);
		destination.setJmsDestination(jmsDestination);
		destination.setQueueOrTopicName("test-queue");
		destination.setDestinationIsQueue(true);
		destination.setQueueOrTopicNameTemplated(false);
		destination.setCustomHeadersEntrySet(Set.of());

		var body = "test-body".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("test-realm", "evt-001", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		destination.doSend(message);

		// assert

		verify(bytesMessage).setStringProperty(Constants.MESSAGE_HEADER_EVENT_KIND, Constants.EVENT);
		verify(bytesMessage).setStringProperty(Constants.MESSAGE_HEADER_EVENT_TYPE, "LOGIN");
		verify(bytesMessage).setStringProperty(Constants.MESSAGE_HEADER_CONTENT_TYPE, "application/json");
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
	public void shouldSendToTemplatedQueue() throws Exception {

		// arrange

		var queue = mock(Queue.class);
		var session = mock(Session.class);
		var producer = mock(MessageProducer.class);
		var bytesMessage = mock(BytesMessage.class);
		when(session.createBytesMessage()).thenReturn(bytesMessage);
		when(session.createQueue("events-my-realm")).thenReturn(queue);

		var destination = new Amqp1Destination();
		destination.setSession(session);
		destination.setProducer(producer);
		destination.setDestinationIsQueue(true);
		destination.setQueueOrTopicNameTemplated(true);
		destination.setQueueOrTopicName("events-${realmLowerCase}");
		destination.setCustomHeadersEntrySet(Set.of());

		var body = "test-body".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("my-realm", "evt-002", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		destination.doSend(message);
		destination.doSend(message);

		// assert

		verify(producer, times(2)).send(queue, bytesMessage);
		verify(session, times(1)).createQueue(any());
	}

	@Test
	public void shouldSendToTemplatedTopic() throws Exception {

		// arrange

		var topic = mock(Topic.class);
		var session = mock(Session.class);
		var producer = mock(MessageProducer.class);
		var bytesMessage = mock(BytesMessage.class);
		when(session.createBytesMessage()).thenReturn(bytesMessage);
		when(session.createTopic("events-login")).thenReturn(topic);

		var destination = new Amqp1Destination();
		destination.setSession(session);
		destination.setProducer(producer);
		destination.setDestinationIsQueue(false);
		destination.setQueueOrTopicNameTemplated(true);
		destination.setQueueOrTopicName("events-${eventTypeLowerCase}");
		destination.setCustomHeadersEntrySet(Set.of());

		var body = "test-body".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("my-realm", "evt-003", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		destination.doSend(message);

		// assert

		verify(producer).send(topic, bytesMessage);
	}

	@Test
	public void shouldSetCustomHeaders() throws Exception {

		// arrange

		var session = mock(Session.class);
		var bytesMessage = mock(BytesMessage.class);
		when(session.createBytesMessage()).thenReturn(bytesMessage);

		var destination = new Amqp1Destination();
		destination.setSession(session);
		destination.setQueueOrTopicName("test-queue");
		destination.setProducer(mock(MessageProducer.class));
		destination.setCustomHeadersEntrySet(Map.of("tenant", "acme").entrySet());

		var body = "test-body".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("my-realm", "evt-004", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		destination.doSend(message);

		// assert

		verify(bytesMessage).setStringProperty("tenant", "acme");
	}

	@Test
	public void shouldThrowWhenTheTemplatedQueueCannotBeCreated() throws Exception {

		// arrange

		var session = mock(Session.class);
		var refusal = new JMSException("not allowed");
		when(session.createQueue("events-test-realm")).thenThrow(refusal);

		var target = new Amqp1Destination();
		target.setSession(session);
		target.setQueueOrTopicName("events-${realmLowerCase}");
		target.setDestinationIsQueue(true);
		target.setQueueOrTopicNameTemplated(true);
		target.setCustomHeadersEntrySet(Set.of());

		var body = "test-body".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("test-realm", "evt-001", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		var thrown = catchThrowable(() -> target.doSend(message));

		// assert

		assertThat(thrown).isInstanceOf(RuntimeException.class).hasCause(refusal);
	}
}
