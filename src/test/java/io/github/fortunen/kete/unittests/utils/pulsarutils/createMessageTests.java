package io.github.fortunen.kete.unittests.utils.pulsarutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import org.apache.pulsar.client.api.Message;
import org.apache.pulsar.client.api.Schema;
import org.apache.pulsar.client.api.TypedMessageBuilder;
import org.apache.pulsar.client.impl.ProducerBase;
import org.apache.pulsar.client.impl.TypedMessageBuilderImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.PulsarUtils;

@SuppressWarnings("unchecked")
public class createMessageTests {

	private static final byte[] BODY = { 0, 1, (byte) 0xFF };

	private ProducerBase<byte[]> producer;

	@BeforeEach
	void setUp() {
		producer = mock(ProducerBase.class);
		when(producer.newMessage()).thenAnswer(invocation -> new TypedMessageBuilderImpl<>(producer, Schema.BYTES));
	}

	private static EventMessage createMessage(String kind, String eventType, byte[] body, String contentType) {
		return new EventMessage("master", "evt-1", body, eventType, contentType, null, kind, null, "SUCCESS");
	}

	// what a consumer reads

	private static Message<byte[]> messageOf(TypedMessageBuilder<byte[]> messageBuilder) {
		return ((TypedMessageBuilderImpl<byte[]>) messageBuilder).getMessage();
	}

	@Test
	public void shouldPutTheEventAndEveryHeaderIntoTheMessage() {

		// arrange

		var customHeaders = new LinkedHashMap<String, String>();
		customHeaders.put("X-Source", "keycloak");
		customHeaders.put("X-Größe", "\"é日\"\n${realm}");
		customHeaders.put("empty", "");

		// act

		var message = messageOf(PulsarUtils.createMessage(producer, createMessage("EVENT", "LOGIN", BODY, "application/json"), customHeaders.entrySet()));

		// assert

		assertThat(message.getData()).containsExactly(BODY);
		assertThat(message.getKey()).isEqualTo("LOGIN");
		assertThat(message.hasBase64EncodedKey()).isFalse();
		assertThat(message.getProperties()).isEqualTo(Map.of(
			"X-Source", "keycloak",
			"X-Größe", "\"é日\"\n${realm}",
			"empty", "",
			"eventkind", "EVENT",
			"eventtype", "LOGIN",
			"contenttype", "application/json"
		));
	}

	@Test
	public void shouldLetTheHeadersOfTheEventWinOverCustomOnes() {

		// arrange

		var customHeaders = Map.of("eventkind", "forged", "eventtype", "forged", "contenttype", "forged");

		// act

		var message = messageOf(PulsarUtils.createMessage(producer, createMessage("ADMIN_EVENT", "CREATE_USER", BODY, "text/csv"), customHeaders.entrySet()));

		// assert

		assertThat(message.getProperties()).isEqualTo(Map.of("eventkind", "ADMIN_EVENT", "eventtype", "CREATE_USER", "contenttype", "text/csv"));
	}

	@Test
	public void shouldNeedNoCustomHeadersAndNoBody() {

		// act

		var message = messageOf(PulsarUtils.createMessage(producer, createMessage("EVENT", "LOGOUT", new byte[0], "text/plain"), Set.of()));

		// assert

		assertThat(message.getData()).isEmpty();
		assertThat(message.getProperties()).isEqualTo(Map.of("eventkind", "EVENT", "eventtype", "LOGOUT", "contenttype", "text/plain"));
	}

	@Test
	public void shouldLeaveTheSendingToTheCaller() {

		// act

		PulsarUtils.createMessage(producer, createMessage("EVENT", "LOGIN", BODY, "application/json"), Set.of());

		// assert

		verify(producer).newMessage();
		verifyNoMoreInteractions(producer);
	}

	@Test
	public void shouldThrowWhenProducerNull() {

		// act

		var thrown = catchThrowable(() -> PulsarUtils.createMessage(null, createMessage("EVENT", "LOGIN", BODY, "text/plain"), Set.of()));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("producer is required");
	}

	@Test
	public void shouldThrowWhenMessageNull() {

		// act

		var thrown = catchThrowable(() -> PulsarUtils.createMessage(producer, null, Set.of()));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("message is required");
	}

	@Test
	public void shouldThrowWhenCustomHeadersNull() {

		// act

		var thrown = catchThrowable(() -> PulsarUtils.createMessage(producer, createMessage("EVENT", "LOGIN", BODY, "text/plain"), null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("customHeaders is required");
	}
}
