package io.github.fortunen.kete.unittests.utils.amqp1utils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import org.apache.qpid.jms.message.JmsBytesMessage;
import org.apache.qpid.jms.provider.amqp.message.AmqpJmsBytesMessageFacade;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.testutils.HostileTextUtils;
import io.github.fortunen.kete.utils.Amqp1Utils;
import jakarta.jms.BytesMessage;
import jakarta.jms.JMSException;
import jakarta.jms.Message;
import jakarta.jms.Session;

public class createMessageTests {

	private static EventMessage createEventMessage(byte[] body) {
		return new EventMessage("test-realm", "evt-001", body, "LOGIN", "application/json", null, Constants.EVENT, null, "success");
	}

	// hands out real messages of the client, which check names and values as they do in production

	private static Session createSession() throws JMSException {

		var session = mock(Session.class);
		when(session.createBytesMessage()).thenAnswer(invocation -> new JmsBytesMessage(new AmqpJmsBytesMessageFacade()));

		return session;
	}

	private static byte[] readBody(Message message) throws JMSException {

		var bytesMessage = (BytesMessage) message;
		bytesMessage.reset();

		var body = new byte[(int) bytesMessage.getBodyLength()];
		bytesMessage.readBytes(body);

		return body;
	}

	// the client lists its own delivery count for every message

	private static Map<String, Object> readProperties(Message message) throws JMSException {

		var properties = new HashMap<String, Object>();

		for (var name : Collections.list(message.getPropertyNames())) {
			properties.put((String) name, message.getObjectProperty((String) name));
		}

		assertThat(properties.remove("JMSXDeliveryCount")).isEqualTo(1);

		return properties;
	}

	@Test
	public void shouldCarryTheBodyAndTheHeaders() throws Exception {

		// arrange

		var body = new byte[] { 0, (byte) 0xFF, (byte) 0x80, 10, 13, 0 };

		// act

		var message = Amqp1Utils.createMessage(createSession(), createEventMessage(body), Set.of(Map.entry("source", "keycloak")));

		// assert

		assertThat(readBody(message)).isEqualTo(body);
		assertThat(readProperties(message)).isEqualTo(Map.of("source", "keycloak", "eventkind", "EVENT", "eventtype", "LOGIN", "contenttype", "application/json"));
	}

	@Test
	public void shouldCarryAnEmptyBody() throws Exception {

		// act

		var message = Amqp1Utils.createMessage(createSession(), createEventMessage(new byte[0]), Set.of());

		// assert

		assertThat(readBody(message)).isEmpty();
		assertThat(readProperties(message)).isEqualTo(Map.of("eventkind", "EVENT", "eventtype", "LOGIN", "contenttype", "application/json"));
	}

	@Test
	public void shouldPreferTheHeadersOfTheEvent() throws Exception {

		// arrange

		var customHeaders = Set.of(Map.entry("eventkind", "fake"), Map.entry("eventtype", "fake"), Map.entry("contenttype", "fake"), Map.entry("EventType", "another header"));

		// act

		var message = Amqp1Utils.createMessage(createSession(), createEventMessage(new byte[] { 1 }), customHeaders);

		// assert

		assertThat(readProperties(message)).isEqualTo(Map.of("eventkind", "EVENT", "eventtype", "LOGIN", "contenttype", "application/json", "EventType", "another header"));
	}

	@Test
	public void shouldKeepTheValuesOfHeadersUnchanged() throws Exception {

		// arrange

		var customHeaders = new LinkedHashMap<String, String>();

		for (var text : HostileTextUtils.createTexts()) {
			customHeaders.put("header" + customHeaders.size(), text);
		}

		// act

		var message = Amqp1Utils.createMessage(createSession(), createEventMessage(new byte[] { 1 }), customHeaders.entrySet());

		// assert

		assertThat(readProperties(message)).containsAllEntriesOf(customHeaders);
	}

	// the documentation says so: the names have to be Java identifiers

	@Test
	public void shouldNameTheHeaderThatJmsDoesNotAllow() throws Exception {

		// arrange

		var session = createSession();

		// act

		var thrown = catchThrowable(() -> Amqp1Utils.createMessage(session, createEventMessage(new byte[] { 1 }), Set.of(Map.entry("X-Source", "keycloak"))));

		// assert

		assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("X-Source");
	}

	@Test
	public void shouldPassOnThatTheSessionIsClosed() throws Exception {

		// arrange

		var session = mock(Session.class);
		var closed = new JMSException("The Session is closed");
		when(session.createBytesMessage()).thenThrow(closed);

		// act

		var thrown = catchThrowable(() -> Amqp1Utils.createMessage(session, createEventMessage(new byte[] { 1 }), Set.of()));

		// assert

		assertThat(thrown).isSameAs(closed);
	}

	@Test
	public void shouldPassOnThatTheBodyCannotBeWritten() throws Exception {

		// arrange

		var body = new byte[] { 1 };
		var session = mock(Session.class);
		var bytesMessage = mock(BytesMessage.class);
		var failure = new JMSException("cannot write");
		when(session.createBytesMessage()).thenReturn(bytesMessage);
		doThrow(failure).when(bytesMessage).writeBytes(body);

		// act

		var thrown = catchThrowable(() -> Amqp1Utils.createMessage(session, createEventMessage(body), Set.of()));

		// assert

		assertThat(thrown).isSameAs(failure);
	}

	@Test
	public void shouldThrowWhenSessionNull() {

		// act

		var thrown = catchThrowable(() -> Amqp1Utils.createMessage(null, createEventMessage(new byte[] { 1 }), Set.of()));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("session is required");
	}

	@Test
	public void shouldThrowWhenMessageNull() {

		// act

		var thrown = catchThrowable(() -> Amqp1Utils.createMessage(createSession(), null, Set.of()));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("message is required");
	}

	@Test
	public void shouldThrowWhenCustomHeadersNull() {

		// act

		var thrown = catchThrowable(() -> Amqp1Utils.createMessage(createSession(), createEventMessage(new byte[] { 1 }), null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("customHeaders is required");
	}
}
