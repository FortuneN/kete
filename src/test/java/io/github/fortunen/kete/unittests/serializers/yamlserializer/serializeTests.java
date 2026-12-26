package io.github.fortunen.kete.unittests.serializers.yamlserializer;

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
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;

import io.github.fortunen.kete.serializers.YamlSerializer;
import io.github.fortunen.kete.testutils.HostileTextUtils;
import io.github.fortunen.kete.testutils.ThreadUtils;

import lombok.SneakyThrows;

public class serializeTests {

	private static final ObjectMapper MAPPER = new ObjectMapper(new YAMLFactory());

	@Test
	public void shouldSerializeEventToYaml() throws Exception {

		// arrange

		var serializer = new YamlSerializer();
		var event = new Event();
		event.setType(EventType.LOGIN);
		event.setRealmId("test-realm");
		event.setUserId("test-user");

		// act

		var result = serializer.serialize(event);

		// assert

		assertThat(result).isNotNull();
		assertThat(result.length > 0).isTrue();
		var parsed = MAPPER.readTree(result);
		assertThat(parsed.get("type").asText()).isEqualTo("LOGIN");
		assertThat(parsed.get("realmId").asText()).isEqualTo("test-realm");
		assertThat(parsed.get("userId").asText()).isEqualTo("test-user");
	}

	@Test
	public void shouldSerializeAdminEventToYaml() throws Exception {

		// arrange

		var serializer = new YamlSerializer();
		var adminEvent = new AdminEvent();
		adminEvent.setOperationType(OperationType.CREATE);
		adminEvent.setRealmId("test-realm");
		adminEvent.setResourceType(ResourceType.USER);

		// act

		var result = serializer.serialize(adminEvent);

		// assert

		assertThat(result).isNotNull();
		assertThat(result.length > 0).isTrue();
		var parsed = MAPPER.readTree(result);
		assertThat(parsed.get("operationType").asText()).isEqualTo("CREATE");
		assertThat(parsed.get("realmId").asText()).isEqualTo("test-realm");
		assertThat(parsed.get("resourceType").asText()).isEqualTo("USER");
	}

	@Test
	public void shouldThrowWhenEventIsNull() {

		// arrange

		var serializer = new YamlSerializer();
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

		var serializer = new YamlSerializer();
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

		var serializer = new YamlSerializer();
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

		var serializer = new YamlSerializer();
		var adminEvent = new AdminEvent();

		// act

		var result = serializer.serialize(adminEvent);

		// assert

		assertThat(result).isNotNull();
		assertThat(result.length > 0).isTrue();
	}

	@Test
	public void shouldReturnApplicationYamlContentType() {

		// arrange

		var serializer = new YamlSerializer();

		// act

		var result = serializer.getContentType();

		// assert

		assertThat(result).isEqualTo("application/yaml");
	}

	@Test
	public void shouldProduceDifferentOutputForDifferentEvents() {

		// arrange

		var serializer = new YamlSerializer();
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
		var yaml1 = new String(result1);
		var yaml2 = new String(result2);
		assertThat(yaml1.contains("LOGIN")).isTrue();
		assertThat(yaml2.contains("LOGOUT")).isTrue();
	}

	@Test
	public void shouldSerializeConsistently() {

		// arrange

		var serializer = new YamlSerializer();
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

		var serializer = new YamlSerializer();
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
		var parsed = MAPPER.readTree(result);
		assertThat(parsed.get("type").asText()).isEqualTo("LOGIN");
		assertThat(parsed.get("realmId").asText()).isEqualTo("realm");
		assertThat(parsed.get("userId").asText()).isEqualTo("user");
		assertThat(parsed.get("sessionId").asText()).isEqualTo("session");
		assertThat(parsed.get("ipAddress").asText()).isEqualTo("127.0.0.1");
		assertThat(parsed.get("clientId").asText()).isEqualTo("client");
		assertThat(parsed.get("time").asLong()).isEqualTo(timestamp);
	}

	@Test
	public void shouldSerializeWithIndentation() {

		// arrange

		var serializer = new YamlSerializer();
		var event = new Event();
		event.setType(EventType.LOGIN);

		// act

		var result = serializer.serialize(event);

		// assert

		var yaml = new String(result);
		// YAML should have newlines for structure
		assertThat(yaml.contains("\n")).isTrue();
	}

	@Test
	public void shouldKeepHostileText() {

		// arrange

		var serializer = new YamlSerializer();
		var texts = HostileTextUtils.createTexts();

		// act

		var results = texts.stream().map(text -> readTexts(serializer.serialize(HostileTextUtils.createEvent(text)))).toList();

		// assert

		// U+0085 is a line break in YAML, and Jackson writes names without quotes: names come from Keycloak's code, not from users

		assertThat(results).isEqualTo(texts.stream().map(text -> List.of(text, text, text.replace('\u0085', ' '))).toList());
	}

	@Test
	public void shouldKeepHostileTextInAdminEvent() {

		// arrange

		var serializer = new YamlSerializer();
		var texts = HostileTextUtils.createTexts();

		// act

		var results = texts.stream().map(text -> readAdminTexts(serializer.serialize(HostileTextUtils.createAdminEvent(text)))).toList();

		// assert

		assertThat(results).isEqualTo(texts.stream().map(text -> List.of(text, text, text)).toList());
	}

	@Test
	public void shouldReplaceHalfCharacters() {

		// arrange

		var serializer = new YamlSerializer();
		var texts = HostileTextUtils.createBrokenTexts();

		// act

		var results = texts.keySet().stream().map(text -> readTexts(serializer.serialize(HostileTextUtils.createEvent(text)))).toList();

		// assert

		assertThat(results).isEqualTo(texts.values().stream().map(text -> List.of(text, text, text)).toList());
	}

	@Test
	public void shouldSerializeTheSameOnManyThreads() {

		// arrange

		var serializer = new YamlSerializer();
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

		var event = MAPPER.readTree(bytes);
		var details = MAPPER.convertValue(event.get("details"), new TypeReference<Map<String, String>>() {});

		return HostileTextUtils.collectTexts(event.get("error").asText(), details);
	}

	@SneakyThrows
	private List<String> readAdminTexts(byte[] bytes) {

		var adminEvent = MAPPER.readTree(bytes);

		return List.of(adminEvent.get("resourcePath").asText(), adminEvent.get("representation").asText(), adminEvent.get("authDetails").get("userId").asText());
	}
}
