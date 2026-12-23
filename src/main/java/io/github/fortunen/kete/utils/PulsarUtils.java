package io.github.fortunen.kete.utils;

public final class PulsarUtils {

	private PulsarUtils() {}

	public static String createBasicAuthenticationParameters(String username, String password) {

		ValidationUtils.requireNonNull(username, "username is required");
		ValidationUtils.requireNonNull(password, "password is required");

		return "{\"userId\":" + toJsonText(username) + ",\"password\":" + toJsonText(password) + "}";
	}

	// credentials that were escaped by hand to fit into the JSON text have to keep working, so only the ones that do not fit are escaped here

	private static String toJsonText(String value) {

		var asConfigured = "\"" + value + "\"";

		return isJsonText(asConfigured) ? asConfigured : JsonUtils.toJson(value);
	}

	private static boolean isJsonText(String json) {

		try {
			var array = JsonUtils.parseJson("[" + json + "]");
			return array.size() == 1 && array.get(0).isTextual();
		} catch (Exception exception) {
			return false;
		}
	}
}
