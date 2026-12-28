package io.github.fortunen.kete.utils;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.slf4j.Logger;

// custom headers of the destinations that send HTTP headers

public final class HeaderUtils {

	private HeaderUtils() {}

	public static final String AUTHORIZATION = "Authorization";

	// upper and lower case mean the same header, so a custom one would go out next to, or instead of, the one of the destination

	public static Map<String, String> withoutHeader(Map<String, String> customHeaders, String name) {

		ValidationUtils.requireNonNull(customHeaders, "customHeaders is required");
		ValidationUtils.requireNonNull(name, "name is required");

		return customHeaders.entrySet().stream()
			.filter(entry -> !name.equalsIgnoreCase(entry.getKey()))
			.collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
	}

	// the clients leave out user:password@ in a URL

	public static void warnAboutCredentialsInUrl(URI url, String instead, Logger log) {

		ValidationUtils.requireNonNull(url, "url is required");
		ValidationUtils.requireNonNull(log, "log is required");

		if (ValidationUtils.isNotNull(url.getRawUserInfo())) {
			log.warn("The user name and password in 'url' are not sent. Use {}", instead);
		}
	}

	// the clients replace each character outside ASCII with a question mark; the value itself may be a secret

	public static void warnAboutLostCharacters(Set<Map.Entry<String, String>> customHeaders, Logger log) {

		ValidationUtils.requireNonNull(customHeaders, "customHeaders is required");
		ValidationUtils.requireNonNull(log, "log is required");

		for (var entry : customHeaders) {
			if (!StandardCharsets.US_ASCII.newEncoder().canEncode(entry.getValue())) {
				log.warn("The value of the header '{}' has characters outside ASCII, which arrive as '?'", entry.getKey());
			}
		}
	}
}
