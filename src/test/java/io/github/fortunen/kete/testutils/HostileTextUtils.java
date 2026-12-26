package io.github.fortunen.kete.testutils;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.keycloak.events.Event;
import org.keycloak.events.EventType;
import org.keycloak.events.admin.AdminEvent;
import org.keycloak.events.admin.AuthDetails;
import org.keycloak.events.admin.OperationType;
import org.keycloak.events.admin.ResourceType;

// Keycloak copies into events what anybody types into the login form or puts into a token, without a login

public final class HostileTextUtils {

	private static final String USERNAME = "username";
	private static final String NAME_MARKER = "the name of this detail is the text";

	private HostileTextUtils() {}

	// text that naive code breaks on, although every character in it is allowed: it must arrive as it was sent

	public static List<String> createTexts() {
		return List.of(
			"", " ", "  a  b  ", "a\tb", "a\nb", "a\r\nb", "a\rb", "a\n", "a\u0085b", "a\u2028b",
			"a\u0000b", "a\u001Bb", "a\u007Fb", "\uFEFFa", "a\uFFFEb", "a\uFFFDb",
			"\uD83D\uDE00 \u65E5\u672C \u00DF \u0130\u0131 e\u0301", "\"'`\\", "\\u0041 \\n", "=1+1", "a,b;c", "a=b&c=d%20+", "# x", "a: b",
			"<a b='c'>&amp;</a>", "]]>", "<!-- -->", "${realmId}", "$1 \\1", "--- a", "&a *b !!c", "~", "yes", "null", "0123", "1e999",
			"'''\"\"\"", "[[[[{{{{", "{\"a\":1}", "x".repeat(40_000)
		);
	}

	// half of a character that needs two halves, and what must arrive instead

	public static Map<String, String> createBrokenTexts() {

		var texts = new LinkedHashMap<String, String>();

		texts.put("a\uD800b", "a\uFFFDb");
		texts.put("a\uDC00b", "a\uFFFDb");
		texts.put("a\uD800", "a\uFFFD");
		texts.put("\uDC00\uD800", "\uFFFD\uFFFD");
		texts.put("\uD800\"\\,\n", "\uFFFD\"\\,\n");
		texts.put("\uD83D\uD83D\uDE00\uDE00", "\uFFFD\uD83D\uDE00\uFFFD");

		return texts;
	}

	public static Event createEvent(String text) {

		var details = new LinkedHashMap<String, String>();
		details.put(USERNAME, text);
		details.put(text, NAME_MARKER);

		var event = new Event();
		event.setId("evt-001");
		event.setTime(1700000000000L);
		event.setType(EventType.LOGIN_ERROR);
		event.setClientId(text);
		event.setError(text);
		event.setDetails(details);

		return event;
	}

	public static AdminEvent createAdminEvent(String text) {

		var authDetails = new AuthDetails();
		authDetails.setUserId(text);

		var adminEvent = new AdminEvent();
		adminEvent.setId("evt-002");
		adminEvent.setTime(1700000000000L);
		adminEvent.setOperationType(OperationType.CREATE);
		adminEvent.setResourceType(ResourceType.USER);
		adminEvent.setResourcePath(text);
		adminEvent.setRepresentation(text);
		adminEvent.setAuthDetails(authDetails);

		return adminEvent;
	}

	// the three places of createEvent() that hold the text: a field, the value of a detail and the name of a detail

	public static List<String> collectTexts(String error, Map<String, String> details) {

		var name = details.entrySet().stream()
			.filter(detail -> NAME_MARKER.equals(detail.getValue()))
			.map(Map.Entry::getKey)
			.findFirst()
			.orElse("the detail with the text as its name is missing");

		return List.of(error, details.getOrDefault(USERNAME, "the detail " + USERNAME + " is missing"), name);
	}
}
