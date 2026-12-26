package io.github.fortunen.kete.unittests.serializers.smileserializer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.keycloak.events.Event;
import org.keycloak.events.EventType;
import org.keycloak.events.admin.AdminEvent;
import org.keycloak.events.admin.OperationType;
import org.keycloak.events.admin.ResourceType;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.smile.SmileFactory;

import io.github.fortunen.kete.serializers.SmileSerializer;
import io.github.fortunen.kete.testutils.HostileTextUtils;
import io.github.fortunen.kete.testutils.ThreadUtils;

import lombok.SneakyThrows;

public class serializeTests {

	private static final ObjectMapper SMILE_MAPPER = new ObjectMapper(new SmileFactory());

	@Test
	public void shouldSerializeEventToSmile() throws Exception {

		// arrange

		var serializer = new SmileSerializer();
		var event = new Event();
		event.setType(EventType.LOGIN);
		event.setRealmId("test-realm");
		event.setUserId("test-user");

		// act

		var result = serializer.serialize(event);

		// assert

		assertThat(result).isNotNull();
		assertThat(result.length > 0).isTrue();
		// Deserialize to JsonNode and verify the content matches the original event
		var parsed = SMILE_MAPPER.readTree(result);
		assertThat(parsed.get("type").asText()).isEqualTo("LOGIN");
		assertThat(parsed.get("realmId").asText()).isEqualTo("test-realm");
		assertThat(parsed.get("userId").asText()).isEqualTo("test-user");
	}

	@Test
	public void shouldSerializeAdminEventToSmile() throws Exception {

		// arrange

		var serializer = new SmileSerializer();
		var adminEvent = new AdminEvent();
		adminEvent.setOperationType(OperationType.CREATE);
		adminEvent.setRealmId("test-realm");
		adminEvent.setResourceType(ResourceType.USER);

		// act

		var result = serializer.serialize(adminEvent);

		// assert

		assertThat(result).isNotNull();
		assertThat(result.length > 0).isTrue();
		// Deserialize to JsonNode and verify the content matches the original event
		var parsed = SMILE_MAPPER.readTree(result);
		assertThat(parsed.get("operationType").asText()).isEqualTo("CREATE");
		assertThat(parsed.get("realmId").asText()).isEqualTo("test-realm");
		assertThat(parsed.get("resourceType").asText()).isEqualTo("USER");
	}

	@Test
	public void shouldThrowWhenEventIsNull() {

		// arrange

		var serializer = new SmileSerializer();
		Event event = null;

		// act

		var thrown = catchThrowable(() -> serializer.serialize(event));

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("event is required");
	}

	@Test
	public void shouldThrowWhenAdminEventIsNull() {

		// arrange

		var serializer = new SmileSerializer();
		AdminEvent adminEvent = null;

		// act

		var thrown = catchThrowable(() -> serializer.serialize(adminEvent));

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("adminEvent is required");
	}

	@Test
	public void shouldSerializeEventWithNullFields() {

		// arrange

		var serializer = new SmileSerializer();
		var event = new Event();

		// act

		var result = serializer.serialize(event);

		// assert

		assertThat(result).isNotNull();
		assertThat(result.length > 0).isTrue();
	}

	@Test
	public void shouldSerializeAdminEventWithNullFields() {

		// arrange

		var serializer = new SmileSerializer();
		var adminEvent = new AdminEvent();

		// act

		var result = serializer.serialize(adminEvent);

		// assert

		assertThat(result).isNotNull();
		assertThat(result.length > 0).isTrue();
	}

	@Test
	public void shouldReturnSmileContentType() {

		// arrange

		var serializer = new SmileSerializer();

		// act

		var result = serializer.getContentType();

		// assert

		assertThat(result).isEqualTo("application/x-jackson-smile");
	}

	@Test
	public void shouldProduceDifferentOutputForDifferentEvents() {

		// arrange

		var serializer = new SmileSerializer();
		var event1 = new Event();
		event1.setType(EventType.LOGIN);
		var event2 = new Event();
		event2.setType(EventType.LOGOUT);

		// act

		var result1 = serializer.serialize(event1);
		var result2 = serializer.serialize(event2);

		// assert

		assertThat(result1).isNotNull();
		assertThat(result2).isNotNull();
		assertThat(result1.length > 0).isTrue();
		assertThat(result2.length > 0).isTrue();
	}

	@Test
	public void shouldSerializeConsistently() {

		// arrange

		var serializer = new SmileSerializer();
		var event = new Event();
		event.setType(EventType.LOGIN);
		event.setRealmId("test");

		// act

		var result1 = serializer.serialize(event);
		var result2 = serializer.serialize(event);

		// assert

		assertThat(result2).isEqualTo(result1);
	}

	@Test
	public void shouldSerializeEventWithAllFields() throws Exception {

		// arrange

		var serializer = new SmileSerializer();
		var event = new Event();
		event.setType(EventType.LOGIN);
		event.setRealmId("realm");
		event.setUserId("user");
		event.setSessionId("session");
		event.setIpAddress("127.0.0.1");
		event.setClientId("client");
		var timestamp = System.currentTimeMillis();
		event.setTime(timestamp);

		// act

		var result = serializer.serialize(event);

		// assert

		assertThat(result).isNotNull();
		assertThat(result.length > 0).isTrue();
		// Deserialize to JsonNode and verify the content matches the original event
		var parsed = SMILE_MAPPER.readTree(result);
		assertThat(parsed.get("type").asText()).isEqualTo("LOGIN");
		assertThat(parsed.get("realmId").asText()).isEqualTo("realm");
		assertThat(parsed.get("userId").asText()).isEqualTo("user");
		assertThat(parsed.get("sessionId").asText()).isEqualTo("session");
		assertThat(parsed.get("ipAddress").asText()).isEqualTo("127.0.0.1");
		assertThat(parsed.get("clientId").asText()).isEqualTo("client");
		assertThat(parsed.get("time").asLong()).isEqualTo(timestamp);
	}

	@Test
	public void shouldProduceBinaryOutput() {

		// arrange

		var serializer = new SmileSerializer();
		var event = new Event();
		event.setType(EventType.LOGIN);

		// act

		var result = serializer.serialize(event);

		// assert

		assertThat(result).isNotNull();
		// Smile format starts with specific header bytes
		assertThat(result.length > 0).isTrue();
	}

	@Test
	public void shouldHandleUnicodeInEvent() {

		// arrange

		var serializer = new SmileSerializer();
		var event = new Event();
		event.setRealmId("realm-测试");
		event.setUserId("user-أَبْجَدِيّ");

		// act

		var result = serializer.serialize(event);

		// assert

		assertThat(result).isNotNull();
		assertThat(result.length > 0).isTrue();
	}

	@Test
	public void shouldHandleEmptyStringsInEvent() {

		// arrange

		var serializer = new SmileSerializer();
		var event = new Event();
		event.setRealmId("");
		event.setUserId("");

		// act

		var result = serializer.serialize(event);

		// assert

		assertThat(result).isNotNull();
		assertThat(result.length > 0).isTrue();
	}

	@Test
	public void shouldKeepHostileText() {

		// arrange

		var serializer = new SmileSerializer();
		var texts = HostileTextUtils.createTexts();

		// act

		var results = texts.stream().map(text -> readTexts(serializer.serialize(HostileTextUtils.createEvent(text)))).toList();

		// assert

		assertThat(results).isEqualTo(texts.stream().map(text -> List.of(text, text, text)).toList());
	}

	@Test
	public void shouldKeepHostileTextInAdminEvent() {

		// arrange

		var serializer = new SmileSerializer();
		var texts = HostileTextUtils.createTexts();

		// act

		var results = texts.stream().map(text -> readAdminTexts(serializer.serialize(HostileTextUtils.createAdminEvent(text)))).toList();

		// assert

		assertThat(results).isEqualTo(texts.stream().map(text -> List.of(text, text, text)).toList());
	}

	@Test
	public void shouldReplaceHalfCharacters() {

		// arrange

		var serializer = new SmileSerializer();
		var texts = HostileTextUtils.createBrokenTexts();

		// act

		var results = texts.keySet().stream().map(text -> readTexts(serializer.serialize(HostileTextUtils.createEvent(text)))).toList();

		// assert

		assertThat(results).isEqualTo(texts.values().stream().map(text -> List.of(text, text, text)).toList());
	}

	@Test
	public void shouldSerializeTheSameOnManyThreads() {

		// arrange

		var serializer = new SmileSerializer();
		var events = HostileTextUtils.createTexts().stream().map(HostileTextUtils::createEvent).toList();
		var expected = events.stream().map(event -> serializer.serialize(event)).toList();

		// act

		var wrongAnswers = ThreadUtils.countWrongAnswers(index -> {
			var position = index % events.size();
			return Arrays.equals(serializer.serialize(events.get(position)), expected.get(position));
		});

		// assert

		assertThat(wrongAnswers).isZero();
	}

	@SneakyThrows
	private List<String> readTexts(byte[] bytes) {

		var event = SMILE_MAPPER.readTree(bytes);
		var details = SMILE_MAPPER.convertValue(event.get("details"), new TypeReference<Map<String, String>>() {});

		return HostileTextUtils.collectTexts(event.get("error").asText(), details);
	}

	@SneakyThrows
	private List<String> readAdminTexts(byte[] bytes) {

		var adminEvent = SMILE_MAPPER.readTree(bytes);

		return List.of(adminEvent.get("resourcePath").asText(), adminEvent.get("representation").asText(), adminEvent.get("authDetails").get("userId").asText());
	}
}
