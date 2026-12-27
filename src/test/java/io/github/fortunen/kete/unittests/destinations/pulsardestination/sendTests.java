package io.github.fortunen.kete.unittests.destinations.pulsardestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.apache.pulsar.client.api.Producer;
import org.apache.pulsar.client.api.ProducerBuilder;
import org.apache.pulsar.client.api.PulsarClient;
import org.apache.pulsar.client.api.PulsarClientException;
import org.apache.pulsar.client.api.TypedMessageBuilder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.destinations.pulsar.PulsarDestination;
import io.github.fortunen.kete.utils.PulsarUtils;
import io.github.fortunen.kete.utils.ValidationUtils;

@SuppressWarnings("unchecked")
public class sendTests {

	private PulsarDestination destination;

	@BeforeEach
	void setUp() {
		destination = new PulsarDestination();
	}

	@AfterEach
	void tearDown() {
		ValidationUtils.tryClose(destination, "destination");
	}

	@Test
	public void shouldSendMessage() throws Exception {

		// arrange

		var producer = mock(Producer.class);
		var messageBuilder = mock(TypedMessageBuilder.class);
		when(producer.newMessage()).thenReturn(messageBuilder);
		when(messageBuilder.value(any())).thenReturn(messageBuilder);
		when(messageBuilder.key(any())).thenReturn(messageBuilder);
		when(messageBuilder.property(any(), any())).thenReturn(messageBuilder);

		destination.setDefaultProducer(producer);
		destination.setTopic("test-topic");
		destination.setTopicTemplated(false);
		destination.setCustomHeadersEntrySet(Set.of());

		var body = "test-body".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("test-realm", "evt-001", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		destination.doSend(message);

		// assert

		verify(producer).newMessage();
		verify(messageBuilder).value(body);
		verify(messageBuilder).key("LOGIN");
		verify(messageBuilder).send();
	}

	@Test
	public void shouldSetStandardHeaders() throws Exception {

		// arrange

		var producer = mock(Producer.class);
		var messageBuilder = mock(TypedMessageBuilder.class);
		when(producer.newMessage()).thenReturn(messageBuilder);
		when(messageBuilder.value(any())).thenReturn(messageBuilder);
		when(messageBuilder.key(any())).thenReturn(messageBuilder);
		when(messageBuilder.property(any(), any())).thenReturn(messageBuilder);

		destination.setDefaultProducer(producer);
		destination.setTopic("test-topic");
		destination.setTopicTemplated(false);
		destination.setCustomHeadersEntrySet(Set.of());

		var body = "test-body".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("test-realm", "evt-001", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		destination.doSend(message);

		// assert

		verify(messageBuilder).property(Constants.MESSAGE_HEADER_EVENT_KIND, Constants.EVENT);
		verify(messageBuilder).property(Constants.MESSAGE_HEADER_EVENT_TYPE, "LOGIN");
		verify(messageBuilder).property(Constants.MESSAGE_HEADER_CONTENT_TYPE, "application/json");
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
	public void shouldKeepOneProducerPerTemplatedTopic() throws Exception {

		// arrange

		var client = mock(PulsarClient.class);
		var producers = Map.of("events-one", mock(Producer.class), "events-two", mock(Producer.class));
		var templatedDestination = new PulsarDestination();

		producers.forEach((topic, producer) -> when(producer.newMessage()).thenReturn(mock(TypedMessageBuilder.class, RETURNS_SELF)));
		when(client.newProducer()).thenAnswer(invocation -> {

			var producerBuilder = mock(ProducerBuilder.class, RETURNS_SELF);

			when(producerBuilder.topic(any())).thenAnswer(call -> {
				when(producerBuilder.create()).thenReturn(producers.get(call.<String>getArgument(0)));
				return producerBuilder;
			});

			return producerBuilder;
		});

		templatedDestination.setClient(client);
		templatedDestination.setTopic("events-${realmLowerCase}");
		templatedDestination.setTopicTemplated(true);
		templatedDestination.setProducerSettings(new PulsarUtils.ProducerSettings(null, null, false, 0, null, null, false, 0, null));
		templatedDestination.setCustomHeadersEntrySet(Set.of());

		// act

		for (var realm : List.of("one", "two", "one")) {
			templatedDestination.doSend(new EventMessage(realm, "evt-001", new byte[] { 1 }, "LOGIN", "application/json", null, Constants.EVENT, null, null));
		}

		// assert

		verify(producers.get("events-one"), times(2)).newMessage();
		verify(producers.get("events-two")).newMessage();
		verify(client, times(2)).newProducer();
	}

	@Test
	public void shouldSetCustomHeaders() throws Exception {

		// arrange

		var producer = mock(Producer.class);
		var messageBuilder = mock(TypedMessageBuilder.class, RETURNS_SELF);
		when(producer.newMessage()).thenReturn(messageBuilder);
		destination.setDefaultProducer(producer);
		destination.setTopic("test-topic");
		destination.setTopicTemplated(false);
		destination.setCustomHeadersEntrySet(Set.of(Map.entry("x-source", "keycloak")));

		var body = "test-body".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("test-realm", "evt-001", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		destination.doSend(message);

		// assert

		verify(messageBuilder).property("x-source", "keycloak");
		verify(messageBuilder).property(Constants.MESSAGE_HEADER_EVENT_TYPE, "LOGIN");
		verify(messageBuilder).send();
	}

	@Test
	public void shouldThrowWhenTheBrokerRefusesTheTemplatedTopic() throws Exception {

		// arrange

		var client = mock(PulsarClient.class);
		var refusal = new PulsarClientException.AuthorizationException("not allowed");
		var producerBuilder = mock(ProducerBuilder.class, RETURNS_SELF);
		when(client.newProducer()).thenReturn(producerBuilder);
		when(producerBuilder.create()).thenThrow(refusal);

		var target = new PulsarDestination();
		target.setClient(client);
		target.setTopic("events-${realmLowerCase}");
		target.setTopicTemplated(true);
		target.setProducerSettings(new PulsarUtils.ProducerSettings(null, null, false, 0, null, null, false, 0, null));
		target.setCustomHeadersEntrySet(Set.of());

		var body = "test-body".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("test-realm", "evt-001", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		var thrown = catchThrowable(() -> target.doSend(message));

		// assert

		assertThat(thrown).isSameAs(refusal);
	}
}
