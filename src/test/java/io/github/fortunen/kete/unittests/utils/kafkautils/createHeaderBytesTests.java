package io.github.fortunen.kete.unittests.utils.kafkautils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.HashMap;
import java.util.LinkedHashMap;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.KafkaUtils;

public class createHeaderBytesTests {

	@Test
	public void shouldEncodeValuesAsUtf8AndKeepTheOrder() {

		// arrange

		var customHeaders = new LinkedHashMap<String, String>();
		customHeaders.put("z", "keycloak");
		customHeaders.put("a", "é日");
		customHeaders.put("X-Größe", "\"a\"\r\n${realm}");
		customHeaders.put("empty", "");

		// act

		var headerBytes = KafkaUtils.createHeaderBytes(customHeaders);

		// assert

		assertThat(headerBytes.keySet()).containsExactly("z", "a", "X-Größe", "empty");
		assertThat(headerBytes.get("z")).containsExactly('k', 'e', 'y', 'c', 'l', 'o', 'a', 'k');
		assertThat(headerBytes.get("a")).containsExactly(0xC3, 0xA9, 0xE6, 0x97, 0xA5);
		assertThat(headerBytes.get("X-Größe")).containsExactly('"', 'a', '"', '\r', '\n', '$', '{', 'r', 'e', 'a', 'l', 'm', '}');
		assertThat(headerBytes.get("empty")).isEmpty();
	}

	@Test
	public void shouldReturnNothingWithoutCustomHeaders() {

		// act

		var headerBytes = KafkaUtils.createHeaderBytes(new HashMap<>());

		// assert

		assertThat(headerBytes).isEmpty();
	}

	@Test
	public void shouldThrowWhenCustomHeadersNull() {

		// act

		var thrown = catchThrowable(() -> KafkaUtils.createHeaderBytes(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("customHeaders is required");
	}
}
