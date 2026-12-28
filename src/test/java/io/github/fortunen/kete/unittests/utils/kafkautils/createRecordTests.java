package io.github.fortunen.kete.unittests.utils.kafkautils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import org.apache.kafka.common.header.internals.RecordHeader;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.KafkaUtils;

public class createRecordTests {

	private static final byte[] BODY = { 0, 1, (byte) 0xFF };

	private static EventMessage createMessage(String kind, String eventType, byte[] body, String contentType) {
		return new EventMessage("master", "evt-1", body, eventType, contentType, null, kind, null, "SUCCESS");
	}

	private static RecordHeader header(String name, String value) {
		return new RecordHeader(name, value == null ? null : value.getBytes(StandardCharsets.UTF_8));
	}

	@Test
	public void shouldSendTheBodyUnderTheEventTypeWithEveryHeader() {

		// arrange

		var customHeaders = new LinkedHashMap<String, byte[]>();
		customHeaders.put("z-source", "keycloak".getBytes(StandardCharsets.UTF_8));
		customHeaders.put("a-größe", "é日".getBytes(StandardCharsets.UTF_8));

		// act

		var producerRecord = KafkaUtils.createRecord("events-é", createMessage("EVENT", "LOGIN", BODY, "application/json"), customHeaders.entrySet());

		// assert

		assertThat(producerRecord.topic()).isEqualTo("events-é");
		assertThat(producerRecord.key()).isEqualTo("LOGIN");
		assertThat(producerRecord.value()).isSameAs(BODY);
		assertThat(producerRecord.partition()).isNull();
		assertThat(producerRecord.timestamp()).isNull();
		assertThat(producerRecord.headers()).containsExactly(
			header("z-source", "keycloak"),
			header("a-größe", "é日"),
			header("eventkind", "EVENT"),
			header("eventtype", "LOGIN"),
			header("contenttype", "application/json")
		);
	}

	// Kafka allows a name more than once, and consumers read the last one

	@Test
	public void shouldLetTheHeadersOfTheEventWinOverCustomOnes() {

		// arrange

		var forged = "forged".getBytes(StandardCharsets.UTF_8);
		var customHeaders = Map.of("eventkind", forged, "eventtype", forged, "contenttype", forged);

		// act

		var headers = KafkaUtils.createRecord("events", createMessage("ADMIN_EVENT", "CREATE_USER", BODY, "text/csv"), customHeaders.entrySet()).headers();

		// assert

		assertThat(headers.lastHeader("eventkind")).isEqualTo(header("eventkind", "ADMIN_EVENT"));
		assertThat(headers.lastHeader("eventtype")).isEqualTo(header("eventtype", "CREATE_USER"));
		assertThat(headers.lastHeader("contenttype")).isEqualTo(header("contenttype", "text/csv"));
	}

	@Test
	public void shouldSendOnlyTheHeadersOfTheEventWithoutCustomOnes() {

		// act

		var producerRecord = KafkaUtils.createRecord("events", createMessage("EVENT", "LOGOUT", new byte[0], "text/plain"), Set.of());

		// assert

		assertThat(producerRecord.value()).isEmpty();
		assertThat(producerRecord.headers()).containsExactly(
			header("eventkind", "EVENT"),
			header("eventtype", "LOGOUT"),
			header("contenttype", "text/plain")
		);
	}

	// a Kafka header may have no value

	@Test
	public void shouldSendHeadersWithoutValueForAnEventWithoutThem() {

		// act

		var headers = KafkaUtils.createRecord("events", createMessage(null, "LOGIN", BODY, " "), Set.of()).headers();

		// assert

		assertThat(headers).containsExactly(header("eventkind", null), header("eventtype", "LOGIN"), header("contenttype", null));
	}

	@Test
	public void shouldThrowWhenTopicNull() {

		// act

		var thrown = catchThrowable(() -> KafkaUtils.createRecord(null, createMessage("EVENT", "LOGIN", BODY, "text/plain"), Set.of()));

		// assert

		assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Topic");
	}

	@Test
	public void shouldThrowWhenMessageNull() {

		// act

		var thrown = catchThrowable(() -> KafkaUtils.createRecord("events", null, Set.of()));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("message is required");
	}

	@Test
	public void shouldThrowWhenCustomHeadersNull() {

		// act

		var thrown = catchThrowable(() -> KafkaUtils.createRecord("events", createMessage("EVENT", "LOGIN", BODY, "text/plain"), null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("customHeaders is required");
	}
}
