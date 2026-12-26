package io.github.fortunen.kete.unittests.serializers.xmlserializer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import io.github.fortunen.kete.serializers.XmlSerializer;
import io.github.fortunen.kete.testutils.HostileTextUtils;
import io.github.fortunen.kete.testutils.ThreadUtils;
import java.io.ByteArrayInputStream;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;
import org.keycloak.events.Event;
import org.keycloak.events.EventType;
import org.keycloak.events.admin.AdminEvent;
import org.keycloak.events.admin.OperationType;
import org.keycloak.events.admin.ResourceType;
import org.w3c.dom.Document;

import lombok.SneakyThrows;

public class serializeTests {

	@Test
	public void shouldSerializeEventToXml() {

		// arrange

		var serializer = new XmlSerializer();
		var event = new Event();
		event.setType(EventType.LOGIN);
		event.setRealmId("test-realm");
		event.setUserId("test-user");

		// act

		var result = serializer.serialize(event);

		// assert

		assertThat(result).isNotNull();
		assertThat(result.length > 0).isTrue();

		var xml = new String(result);
		// Verify XML structure with element tags and values
		assertThat(xml).matches(Pattern.compile(".*<type>LOGIN</type>.*", Pattern.DOTALL));
		assertThat(xml).matches(Pattern.compile(".*<realmId>test-realm</realmId>.*", Pattern.DOTALL));
		assertThat(xml).matches(Pattern.compile(".*<userId>test-user</userId>.*", Pattern.DOTALL));
	}

	@Test
	public void shouldSerializeAdminEventToXml() {

		// arrange

		var serializer = new XmlSerializer();
		var adminEvent = new AdminEvent();
		adminEvent.setOperationType(OperationType.CREATE);
		adminEvent.setRealmId("test-realm");
		adminEvent.setResourceType(ResourceType.USER);

		// act

		var result = serializer.serialize(adminEvent);

		// assert

		assertThat(result).isNotNull();
		assertThat(result.length > 0).isTrue();

		var xml = new String(result);
		// Verify XML structure with element tags and values
		assertThat(xml).matches(Pattern.compile(".*<operationType>CREATE</operationType>.*", Pattern.DOTALL));
		assertThat(xml).matches(Pattern.compile(".*<realmId>test-realm</realmId>.*", Pattern.DOTALL));
		assertThat(xml).matches(Pattern.compile(".*<resourceType>USER</resourceType>.*", Pattern.DOTALL));
	}

	@Test
	public void shouldThrowWhenEventIsNull() {

		// arrange

		var serializer = new XmlSerializer();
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

		var serializer = new XmlSerializer();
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

		var serializer = new XmlSerializer();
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

		var serializer = new XmlSerializer();
		var adminEvent = new AdminEvent();

		// act

		var result = serializer.serialize(adminEvent);

		// assert

		assertThat(result).isNotNull();
		assertThat(result.length > 0).isTrue();
	}

	@Test
	public void shouldSerializeEventWithAllFields() {

		// arrange

		var serializer = new XmlSerializer();
		var event = new Event();
		event.setType(EventType.LOGIN);
		event.setRealmId("realm");
		event.setUserId("user");
		event.setSessionId("session");
		event.setIpAddress("127.0.0.1");
		event.setClientId("client");
		var eventTime = 1234567890L;
		event.setTime(eventTime);

		// act

		var result = serializer.serialize(event);

		// assert

		assertThat(result).isNotNull();
		assertThat(result.length > 0).isTrue();

		var xml = new String(result);
		// Verify XML structure with element tags and values
		assertThat(xml).matches(Pattern.compile(".*<type>LOGIN</type>.*", Pattern.DOTALL));
		assertThat(xml).matches(Pattern.compile(".*<realmId>realm</realmId>.*", Pattern.DOTALL));
		assertThat(xml).matches(Pattern.compile(".*<userId>user</userId>.*", Pattern.DOTALL));
		assertThat(xml).matches(Pattern.compile(".*<sessionId>session</sessionId>.*", Pattern.DOTALL));
		assertThat(xml).matches(Pattern.compile(".*<ipAddress>127.0.0.1</ipAddress>.*", Pattern.DOTALL));
		assertThat(xml).matches(Pattern.compile(".*<clientId>client</clientId>.*", Pattern.DOTALL));
		assertThat(xml).matches(Pattern.compile(".*<time>1234567890</time>.*", Pattern.DOTALL));
	}

	@Test
	public void shouldReturnApplicationXmlContentType() {

		// arrange

		var serializer = new XmlSerializer();

		// act

		var result = serializer.getContentType();

		// assert

		assertThat(result).isEqualTo("application/xml");
	}

	@Test
	public void shouldProduceDifferentOutputForDifferentEvents() {

		// arrange

		var serializer = new XmlSerializer();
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

		var xml1 = new String(result1);
		var xml2 = new String(result2);
		// Verify XML structure with element tags and values
		assertThat(xml1).matches(Pattern.compile(".*<type>LOGIN</type>.*", Pattern.DOTALL));
		assertThat(xml2).matches(Pattern.compile(".*<type>LOGOUT</type>.*", Pattern.DOTALL));
	}

	@Test
	public void shouldSerializeConsistently() {

		// arrange

		var serializer = new XmlSerializer();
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
	public void shouldReplaceCharactersXmlDoesNotAllow() throws Exception {

		// arrange

		var serializer = new XmlSerializer();
		var event = new Event();
		event.setType(EventType.LOGIN_ERROR);
		event.setDetails(Map.of("username", "a\u0001b\u0000c\uD83Dd\te\uD83D\uDE00"));

		// act

		var result = serializer.serialize(event);

		// assert

		var document = parseXml(result);
		assertThat(document.getElementsByTagName("type").item(0).getTextContent()).isEqualTo("LOGIN_ERROR");
		assertThat(document.getElementsByTagName("username").item(0).getTextContent()).isEqualTo("a\uFFFDb\uFFFDc\uFFFDd\te\uD83D\uDE00");
	}

	@Test
	public void shouldReplaceCharactersXmlDoesNotAllowInAdminEvent() throws Exception {

		// arrange

		var serializer = new XmlSerializer();
		var adminEvent = new AdminEvent();
		adminEvent.setOperationType(OperationType.CREATE);
		adminEvent.setRepresentation("before\u0001after");

		// act

		var result = serializer.serialize(adminEvent);

		// assert

		assertThat(parseXml(result).getElementsByTagName("representation").item(0).getTextContent()).isEqualTo("before\uFFFDafter");
	}

	@Test
	public void shouldWriteReadableXmlWhenDetailNamesAreNotElementNames() throws Exception {

		// arrange

		var serializer = new XmlSerializer();
		var event = new Event();
		event.setDetails(Map.of("my key", "first", "1key", "second", "auth_method", "third"));

		// act

		var result = serializer.serialize(event);

		// assert

		var document = parseXml(result);
		assertThat(document.getElementsByTagName("my_key").item(0).getTextContent()).isEqualTo("first");
		assertThat(document.getElementsByTagName("_1key").item(0).getTextContent()).isEqualTo("second");
		assertThat(document.getElementsByTagName("auth_method").item(0).getTextContent()).isEqualTo("third");
	}

	private Document parseXml(byte[] xml) throws Exception {

		return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new ByteArrayInputStream(xml));
	}

	@Test
	public void shouldKeepHostileText() {

		// arrange

		var serializer = new XmlSerializer();
		var texts = HostileTextUtils.createTexts();

		// act

		var results = texts.stream().map(text -> readTexts(serializer.serialize(createEvent(text)))).toList();

		// assert

		assertThat(results).isEqualTo(texts.stream().map(text -> List.of(withoutForbiddenCharacters(text), withoutForbiddenCharacters(text))).toList());
	}

	@Test
	public void shouldKeepHostileTextInAdminEvent() {

		// arrange

		var serializer = new XmlSerializer();
		var texts = HostileTextUtils.createTexts();

		// act

		var results = texts.stream().map(text -> readAdminTexts(serializer.serialize(HostileTextUtils.createAdminEvent(text)))).toList();

		// assert

		assertThat(results).isEqualTo(texts.stream().map(text -> List.of(withoutForbiddenCharacters(text), withoutForbiddenCharacters(text), withoutForbiddenCharacters(text))).toList());
	}

	@Test
	public void shouldReplaceHalfCharacters() {

		// arrange

		var serializer = new XmlSerializer();
		var texts = HostileTextUtils.createBrokenTexts();

		// act

		var results = texts.keySet().stream().map(text -> readTexts(serializer.serialize(createEvent(text)))).toList();

		// assert

		assertThat(results).isEqualTo(texts.values().stream().map(text -> List.of(text, text)).toList());
	}

	@Test
	public void shouldSerializeTheSameOnManyThreads() {

		// arrange

		var serializer = new XmlSerializer();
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

	// XML names cannot hold most of the texts, and long names are more than Java's reader accepts, so the event has the text in values only

	private Event createEvent(String text) {

		var event = HostileTextUtils.createEvent(text);
		event.setDetails(Map.of("username", text));

		return event;
	}

	@SneakyThrows
	private List<String> readTexts(byte[] bytes) {

		var document = parseXml(bytes);

		return List.of(document.getElementsByTagName("error").item(0).getTextContent(), document.getElementsByTagName("username").item(0).getTextContent());
	}

	@SneakyThrows
	private List<String> readAdminTexts(byte[] bytes) {

		var document = parseXml(bytes);

		return List.of(document.getElementsByTagName("resourcePath").item(0).getTextContent(), document.getElementsByTagName("representation").item(0).getTextContent(), document.getElementsByTagName("userId").item(0).getTextContent());
	}

	private String withoutForbiddenCharacters(String text) {

		return text.replaceAll("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F\\uFFFE\\uFFFF]", "\uFFFD");
	}
}
