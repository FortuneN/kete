package io.github.fortunen.kete.unittests.serializers.templateserializer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.io.ByteArrayInputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.xml.parsers.DocumentBuilderFactory;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.Test;
import org.keycloak.events.Event;
import org.keycloak.events.EventType;
import org.keycloak.events.admin.AdminEvent;
import org.keycloak.events.admin.AuthDetails;
import org.keycloak.events.admin.OperationType;
import org.keycloak.events.admin.ResourceType;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.csv.CsvMapper;
import com.fasterxml.jackson.dataformat.csv.CsvSchema;

import io.github.fortunen.kete.serializers.JsonSerializer;
import io.github.fortunen.kete.serializers.TemplateSerializer;
import io.github.fortunen.kete.testutils.HostileTextUtils;
import io.github.fortunen.kete.testutils.ThreadUtils;

import lombok.SneakyThrows;

public class serializeTests {

	private TemplateSerializer createSerializer(String template) {
		return createSerializer(template, "none");
	}

	private TemplateSerializer createSerializer(String template, String variableEscape) {

		var serializer = new TemplateSerializer();
		var map = new HashMap<String, Object>();
		map.put("template-file-text", template);

		if (variableEscape != null) {
			map.put("variable-escape", variableEscape);
		}

		serializer.setConfiguration(new MapConfiguration(map));
		serializer.initialize();
		return serializer;
	}

	// region Event serialization

	@Test
	public void shouldSerializeEventWithAllFields() {

		// arrange

		var serializer = createSerializer("${id} ${type} ${realmId} ${realmName} ${clientId} ${userId} ${sessionId} ${ipAddress} ${time}");
		var event = new Event();
		event.setId("evt-001");
		event.setType(EventType.LOGIN);
		event.setRealmId("test-realm");
		event.setRealmName("Test Realm");
		event.setClientId("my-client");
		event.setUserId("user-123");
		event.setSessionId("session-456");
		event.setIpAddress("192.168.1.1");
		event.setTime(1707500000000L);

		// act

		var result = serializer.serialize(event);

		// assert

		var output = new String(result, StandardCharsets.UTF_8);
		assertThat(output).isEqualTo("evt-001 LOGIN test-realm Test Realm my-client user-123 session-456 192.168.1.1 1707500000000");
	}

	@Test
	public void shouldSerializeEventWithError() {

		// arrange

		var serializer = createSerializer("Error: ${error} for ${userId}");
		var event = new Event();
		event.setType(EventType.LOGIN_ERROR);
		event.setError("invalid_user_credentials");
		event.setUserId("user-123");

		// act

		var result = serializer.serialize(event);

		// assert

		var output = new String(result, StandardCharsets.UTF_8);
		assertThat(output).isEqualTo("Error: invalid_user_credentials for user-123");
	}

	@Test
	public void shouldSerializeEventWithDetails() {

		// arrange

		var serializer = createSerializer("User ${details.username} logged in via ${details.auth_method}");
		var event = new Event();
		event.setType(EventType.LOGIN);
		event.setDetails(Map.of("username", "john", "auth_method", "password"));

		// act

		var result = serializer.serialize(event);

		// assert

		var output = new String(result, StandardCharsets.UTF_8);
		assertThat(output).isEqualTo("User john logged in via password");
	}

	@Test
	public void shouldSerializeEventDetailsCamelCase() {

		// arrange

		var serializer = createSerializer("Redirect: ${details.redirectUri}");
		var event = new Event();
		event.setType(EventType.LOGIN);
		event.setDetails(Map.of("redirect_uri", "https://example.com/callback"));

		// act

		var result = serializer.serialize(event);

		// assert

		var output = new String(result, StandardCharsets.UTF_8);
		assertThat(output).isEqualTo("Redirect: https://example.com/callback");
	}

	@Test
	public void shouldResolveUndefinedVariablesToEmptyString() {

		// arrange

		var serializer = createSerializer("Type: ${type}, Error: ${error}");
		var event = new Event();
		event.setType(EventType.LOGIN);

		// act

		var result = serializer.serialize(event);

		// assert

		var output = new String(result, StandardCharsets.UTF_8);
		assertThat(output).isEqualTo("Type: LOGIN, Error: ");
	}

	@Test
	public void shouldHandleEventWithNullFields() {

		// arrange

		var serializer = createSerializer("${type} ${realmId} ${userId}");
		var event = new Event();

		// act

		var result = serializer.serialize(event);

		// assert

		var output = new String(result, StandardCharsets.UTF_8);
		assertThat(output).isEqualTo("  ");
	}

	@Test
	public void shouldThrowWhenEventIsNull() {

		// arrange

		var serializer = createSerializer("test");
		Event event = null;

		// act

		var thrown = catchThrowable(() -> serializer.serialize(event));

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("event is required");
	}

	// endregion

	// region AdminEvent serialization

	@Test
	public void shouldSerializeAdminEventWithAllFields() {

		// arrange

		var serializer = createSerializer("${id} ${operationType} ${resourceType} ${realmId} ${realmName} ${resourcePath} ${time}");
		var adminEvent = new AdminEvent();
		adminEvent.setId("adm-001");
		adminEvent.setOperationType(OperationType.CREATE);
		adminEvent.setResourceType(ResourceType.USER);
		adminEvent.setRealmId("test-realm");
		adminEvent.setRealmName("Test Realm");
		adminEvent.setResourcePath("users/abc-123");
		adminEvent.setTime(1707500000000L);

		// act

		var result = serializer.serialize(adminEvent);

		// assert

		var output = new String(result, StandardCharsets.UTF_8);
		assertThat(output).isEqualTo("adm-001 CREATE USER test-realm Test Realm users/abc-123 1707500000000");
	}

	@Test
	public void shouldSerializeAdminEventWithAuthDetails() {

		// arrange

		var serializer = createSerializer("${authDetails.realmId} ${authDetails.realmName} ${authDetails.userId} from ${authDetails.ipAddress} on ${authDetails.clientId}");
		var adminEvent = new AdminEvent();
		adminEvent.setOperationType(OperationType.CREATE);
		var authDetails = new AuthDetails();
		authDetails.setRealmId("auth-realm");
		authDetails.setRealmName("Auth Realm");
		authDetails.setUserId("admin-uuid");
		authDetails.setIpAddress("10.0.0.1");
		authDetails.setClientId("admin-cli");
		adminEvent.setAuthDetails(authDetails);

		// act

		var result = serializer.serialize(adminEvent);

		// assert

		var output = new String(result, StandardCharsets.UTF_8);
		assertThat(output).isEqualTo("auth-realm Auth Realm admin-uuid from 10.0.0.1 on admin-cli");
	}

	@Test
	public void shouldSerializeAdminEventWithRepresentation() {

		// arrange

		var serializer = createSerializer("Representation: ${representation}");
		var adminEvent = new AdminEvent();
		adminEvent.setOperationType(OperationType.CREATE);
		adminEvent.setRepresentation("{\"username\":\"john\"}");

		// act

		var result = serializer.serialize(adminEvent);

		// assert

		var output = new String(result, StandardCharsets.UTF_8);
		assertThat(output).isEqualTo("Representation: {\"username\":\"john\"}");
	}

	@Test
	public void shouldSerializeAdminEventWithError() {

		// arrange

		var serializer = createSerializer("${operationType} failed: ${error}");
		var adminEvent = new AdminEvent();
		adminEvent.setOperationType(OperationType.CREATE);
		adminEvent.setError("user_exists");

		// act

		var result = new String(serializer.serialize(adminEvent), StandardCharsets.UTF_8);

		// assert

		assertThat(result).isEqualTo("CREATE failed: user_exists");
	}

	@Test
	public void shouldHandleAdminEventWithNullAuthDetails() {

		// arrange

		var serializer = createSerializer("${authDetails.userId}: ${operationType}");
		var adminEvent = new AdminEvent();
		adminEvent.setOperationType(OperationType.DELETE);

		// act

		var result = serializer.serialize(adminEvent);

		// assert

		var output = new String(result, StandardCharsets.UTF_8);
		assertThat(output).isEqualTo(": DELETE");
	}

	@Test
	public void shouldThrowWhenAdminEventIsNull() {

		// arrange

		var serializer = createSerializer("test");
		AdminEvent adminEvent = null;

		// act

		var thrown = catchThrowable(() -> serializer.serialize(adminEvent));

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("adminEvent is required");
	}

	// endregion

	// region Global escape

	@Test
	public void shouldApplyGlobalJsonEscape() {

		// arrange

		var serializer = createSerializer("${realmId}", "json");
		var event = new Event();
		event.setType(EventType.LOGIN);
		event.setRealmId("realm\"with\"quotes");

		// act

		var result = serializer.serialize(event);

		// assert

		var output = new String(result, StandardCharsets.UTF_8);
		assertThat(output).isEqualTo("realm\\\"with\\\"quotes");
	}

	@Test
	public void shouldApplyGlobalXmlEscape() {

		// arrange

		var serializer = createSerializer("${realmId}", "xml");
		var event = new Event();
		event.setType(EventType.LOGIN);
		event.setRealmId("realm<with>&");

		// act

		var result = serializer.serialize(event);

		// assert

		var output = new String(result, StandardCharsets.UTF_8);
		assertThat(output).isEqualTo("realm&lt;with&gt;&amp;");
	}

	@Test
	public void shouldApplyGlobalUrlEscape() {

		// arrange

		var serializer = createSerializer("${realmId}", "url");
		var event = new Event();
		event.setType(EventType.LOGIN);
		event.setRealmId("realm with spaces");

		// act

		var result = serializer.serialize(event);

		// assert

		var output = new String(result, StandardCharsets.UTF_8);
		assertThat(output).isEqualTo("realm+with+spaces");
	}

	// endregion

	// region Per-variable filter override

	@Test
	public void shouldApplyPerVariableFilterOverride() {

		// arrange

		var serializer = createSerializer("${realmId:json} ${userId:none}", "xml");
		var event = new Event();
		event.setType(EventType.LOGIN);
		event.setRealmId("realm\"test");
		event.setUserId("user<raw>");

		// act

		var result = serializer.serialize(event);

		// assert

		var output = new String(result, StandardCharsets.UTF_8);
		assertThat(output).isEqualTo("realm\\\"test user<raw>");
	}

	@Test
	public void shouldOverrideGlobalEscapeWithNone() {

		// arrange

		var serializer = createSerializer("${realmId:none}", "json");
		var event = new Event();
		event.setType(EventType.LOGIN);
		event.setRealmId("realm\"quotes");

		// act

		var result = serializer.serialize(event);

		// assert

		var output = new String(result, StandardCharsets.UTF_8);
		assertThat(output).isEqualTo("realm\"quotes");
	}

	// endregion

	// region Static template (no variables)

	@Test
	public void shouldReturnStaticTemplateWithNoVariables() {

		// arrange

		var serializer = createSerializer("Hello World!");
		var event = new Event();
		event.setType(EventType.LOGIN);

		// act

		var result = serializer.serialize(event);

		// assert

		var output = new String(result, StandardCharsets.UTF_8);
		assertThat(output).isEqualTo("Hello World!");
	}

	// endregion

	// region eventJson

	@Test
	public void shouldResolveEventJsonToJsonSerializerOutputForEvent() {

		// arrange

		var serializer = createSerializer("${eventJson}");
		var event = new Event();
		event.setId("evt-001");
		event.setType(EventType.REGISTER);
		event.setRealmId("test-realm");
		event.setUserId("user-123");
		event.setTime(1707500000000L);
		event.setDetails(Map.of("username", "john"));

		// act

		var result = serializer.serialize(event);

		// assert

		assertThat(result).isEqualTo(new JsonSerializer().serialize(event));
	}

	@Test
	public void shouldResolveEventJsonToJsonSerializerOutputForAdminEvent() {

		// arrange

		var serializer = createSerializer("${eventJson}");
		var adminEvent = new AdminEvent();
		adminEvent.setId("adm-001");
		adminEvent.setOperationType(OperationType.CREATE);
		adminEvent.setResourceType(ResourceType.USER);
		adminEvent.setResourcePath("users/abc-123");
		adminEvent.setRepresentation("{\"username\":\"john\"}");
		adminEvent.setTime(1707500000000L);

		// act

		var result = serializer.serialize(adminEvent);

		// assert

		assertThat(result).isEqualTo(new JsonSerializer().serialize(adminEvent));
	}

	@Test
	public void shouldEmbedEventJsonInEnvelope() {

		// arrange

		var serializer = createSerializer("{\"ts\":${time},\"src\":\"auth\",\"payload\":${eventJson}}");
		var event = new Event();
		event.setId("evt-001");
		event.setType(EventType.REGISTER);
		event.setTime(1707500000000L);

		// act

		var result = serializer.serialize(event);

		// assert

		var output = new String(result, StandardCharsets.UTF_8);
		var payload = new String(new JsonSerializer().serialize(event), StandardCharsets.UTF_8);
		assertThat(output).isEqualTo("{\"ts\":1707500000000,\"src\":\"auth\",\"payload\":" + payload + "}");
	}

	@Test
	public void shouldJsonEscapeEventJsonWithGlobalJsonEscape() {

		// arrange

		var serializer = createSerializer("{\"payload\":\"${eventJson}\"}", "json");
		var event = new Event();
		event.setId("evt-001");
		event.setType(EventType.REGISTER);

		// act

		var result = serializer.serialize(event);

		// assert

		var output = new String(result, StandardCharsets.UTF_8);
		var payload = new String(new JsonSerializer().serialize(event), StandardCharsets.UTF_8);
		assertThat(output).isEqualTo("{\"payload\":\"" + TemplateSerializer.escapeJson(payload) + "\"}");
	}

	@Test
	public void shouldNotSerializeEventJsonWhenTemplateDoesNotUseIt() {

		// arrange

		var serializer = createSerializer("${id}");

		// act

		var eventJsonUsed = serializer.isEventJsonUsed();

		// assert

		assertThat(eventJsonUsed).isFalse();
	}

	@Test
	public void shouldSerializeEventJsonWhenTemplateUsesItWithFilter() {

		// arrange

		var serializer = createSerializer("${eventJson:none}", "json");

		// act

		var eventJsonUsed = serializer.isEventJsonUsed();

		// assert

		assertThat(eventJsonUsed).isTrue();
	}

	// endregion

	// region Substitution in values

	@Test
	public void shouldNotResolvePlaceholdersInsideEventValues() {

		// arrange

		var serializer = createSerializer("{\"name\":\"${details.first_name}\"}", "json");
		var event = new Event();
		event.setId("evt-001");
		event.setType(EventType.UPDATE_PROFILE);
		event.setDetails(Map.of("first_name", "${details.last_name:none}", "last_name", "x\",\"injected\":true,\"y\":\""));

		// act

		var result = serializer.serialize(event);

		// assert

		var output = new String(result, StandardCharsets.UTF_8);
		assertThat(output).isEqualTo("{\"name\":\"${details.last_name:none}\"}");
	}

	@Test
	public void shouldNotFailOnSelfReferencingEventValue() {

		// arrange

		var serializer = createSerializer("${details.first_name}");
		var event = new Event();
		event.setType(EventType.UPDATE_PROFILE);
		event.setDetails(Map.of("first_name", "${details.first_name}"));

		// act

		var result = serializer.serialize(event);

		// assert

		var output = new String(result, StandardCharsets.UTF_8);
		assertThat(output).isEqualTo("${details.first_name}");
	}

	@Test
	public void shouldNotResolvePlaceholdersInsideAdminEventRepresentation() {

		// arrange

		var serializer = createSerializer("${representation}");
		var adminEvent = new AdminEvent();
		adminEvent.setId("adm-001");
		adminEvent.setOperationType(OperationType.UPDATE);
		adminEvent.setRepresentation("{\"firstName\":\"${id}\"}");

		// act

		var result = serializer.serialize(adminEvent);

		// assert

		var output = new String(result, StandardCharsets.UTF_8);
		assertThat(output).isEqualTo("{\"firstName\":\"${id}\"}");
	}

	@Test
	public void shouldNotResolvePlaceholdersInsideEventJson() {

		// arrange

		var serializer = createSerializer("${eventJson:none}");
		var event = new Event();
		event.setId("evt-001");
		event.setType(EventType.UPDATE_PROFILE);
		event.setDetails(Map.of("first_name", "${id}", "last_name", "${eventJson}"));

		// act

		var result = serializer.serialize(event);

		// assert

		assertThat(result).isEqualTo(new JsonSerializer().serialize(event));
	}

	@Test
	public void shouldNotResolvePlaceholdersInsideAdminEventJson() {

		// arrange

		var serializer = createSerializer("${eventJson:none}");
		var adminEvent = new AdminEvent();
		adminEvent.setId("adm-001");
		adminEvent.setOperationType(OperationType.UPDATE);
		adminEvent.setRepresentation("{\"firstName\":\"${id}\",\"lastName\":\"${eventJson}\"}");

		// act

		var result = serializer.serialize(adminEvent);

		// assert

		assertThat(result).isEqualTo(new JsonSerializer().serialize(adminEvent));
	}

	// endregion

	// region Consistency

	@Test
	public void shouldSerializeConsistently() {

		// arrange

		var serializer = createSerializer("${type} ${realmId}");
		var event = new Event();
		event.setType(EventType.LOGIN);
		event.setRealmId("test-realm");

		// act

		var result1 = serializer.serialize(event);
		var result2 = serializer.serialize(event);

		// assert

		assertThat(result2).isEqualTo(result1);
	}

	// endregion

	@Test
	public void shouldKeepHostileTextInJson() {

		// arrange

		var serializer = createSerializer("{\"error\":\"${error:json}\",\"username\":\"${details.username:json}\"}");
		var texts = HostileTextUtils.createTexts();

		// act

		var results = texts.stream().map(text -> readInJson(serializer.serialize(HostileTextUtils.createEvent(text)))).toList();

		// assert

		assertThat(results).isEqualTo(texts.stream().map(text -> List.of(text, text)).toList());
	}

	@Test
	public void shouldKeepHostileTextInXml() {

		// arrange

		var serializer = createSerializer("<event><error>${error:xml}</error><username>${details.username:xml}</username></event>");
		var texts = HostileTextUtils.createTexts();

		// act

		var results = texts.stream().map(text -> readInXml(serializer.serialize(HostileTextUtils.createEvent(text)))).toList();

		// assert

		assertThat(results).isEqualTo(texts.stream().map(text -> List.of(asXmlText(text), asXmlText(text))).toList());
	}

	@Test
	public void shouldKeepHostileTextInCsv() {

		// arrange

		var serializer = createSerializer("error,username\n${error:csv},${details.username:csv}\n");
		var texts = HostileTextUtils.createTexts();

		// act

		var results = texts.stream().map(text -> readInCsv(serializer.serialize(HostileTextUtils.createEvent(text)))).toList();

		// assert

		assertThat(results).isEqualTo(texts.stream().map(text -> List.of(text, text)).toList());
	}

	@Test
	public void shouldKeepHostileTextInUrl() {

		// arrange

		var serializer = createSerializer("${error:url}&${details.username:url}");
		var texts = HostileTextUtils.createTexts();

		// act

		var results = texts.stream().map(text -> readInUrl(serializer.serialize(HostileTextUtils.createEvent(text)))).toList();

		// assert

		assertThat(results).isEqualTo(texts.stream().map(text -> List.of(text, text)).toList());
	}

	@Test
	public void shouldKeepHostileTextInBase64() {

		// arrange

		var serializer = createSerializer("${error:base64}&${details.username:base64}");
		var texts = HostileTextUtils.createTexts();

		// act

		var results = texts.stream().map(text -> readInBase64(serializer.serialize(HostileTextUtils.createEvent(text)))).toList();

		// assert

		assertThat(results).isEqualTo(texts.stream().map(text -> List.of(text, text)).toList());
	}

	@Test
	public void shouldReplaceHalfCharactersInXml() {

		// arrange

		var serializer = createSerializer("<event><error>${error:xml}</error><username>${details.username:xml}</username></event>");
		var texts = HostileTextUtils.createBrokenTexts();

		// act

		var results = texts.keySet().stream().map(text -> readInXml(serializer.serialize(HostileTextUtils.createEvent(text)))).toList();

		// assert

		assertThat(results).isEqualTo(texts.values().stream().map(text -> List.of(text, text)).toList());
	}

	@Test
	public void shouldReplaceHalfCharactersWithQuestionMarks() {

		// arrange

		var serializer = createSerializer("{\"error\":\"${error:json}\",\"username\":\"${details.username:json}\"}");
		var texts = HostileTextUtils.createBrokenTexts();

		// act

		var results = texts.keySet().stream().map(text -> readInJson(serializer.serialize(HostileTextUtils.createEvent(text)))).toList();

		// assert

		assertThat(results).isEqualTo(texts.values().stream().map(text -> List.of(text.replace('\uFFFD', '?'), text.replace('\uFFFD', '?'))).toList());
	}

	@Test
	public void shouldSerializeTheSameOnManyThreads() {

		// arrange

		var serializer = createSerializer("{\"error\":\"${error:json}\",\"username\":\"${details.username:json}\"}");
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
	private List<String> readInJson(byte[] bytes) {

		var event = new ObjectMapper().readTree(bytes);

		return List.of(event.get("error").asText(), event.get("username").asText());
	}

	@SneakyThrows
	private List<String> readInXml(byte[] bytes) {

		var document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new ByteArrayInputStream(bytes));

		return List.of(document.getElementsByTagName("error").item(0).getTextContent(), document.getElementsByTagName("username").item(0).getTextContent());
	}

	@SneakyThrows
	private List<String> readInCsv(byte[] bytes) {

		try (var rows = new CsvMapper().readerForMapOf(String.class).with(CsvSchema.emptySchema().withHeader()).<Map<String, String>>readValues(bytes)) {

			var row = rows.next();
			assertThat(rows.hasNext()).isFalse();

			return List.of(row.get("error"), row.get("username"));
		}
	}

	private List<String> readInUrl(byte[] bytes) {

		return Arrays.stream(new String(bytes, StandardCharsets.UTF_8).split("&", -1)).map(value -> URLDecoder.decode(value, StandardCharsets.UTF_8)).toList();
	}

	private List<String> readInBase64(byte[] bytes) {

		return Arrays.stream(new String(bytes, StandardCharsets.UTF_8).split("&", -1)).map(value -> new String(Base64.getDecoder().decode(value), StandardCharsets.UTF_8)).toList();
	}

	// XML forbids most control characters, and every XML reader turns all line breaks into "\n"

	private String asXmlText(String text) {

		return text.replaceAll("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F\\uFFFE\\uFFFF]", "\uFFFD").replaceAll("\\r\\n?", "\n");
	}
}
