package io.github.fortunen.kete.unittests.utils.jsonutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import io.github.fortunen.kete.utils.JsonUtils;
import java.util.Map;
import org.junit.jupiter.api.Test;

public class toJsonTests {

	@Test
	public void shouldWriteMapAsJson() {

		// act

		var result = JsonUtils.toJson(Map.of("key", "a\"b\\c"));

		// assert

		assertThat(result).isEqualTo("{\"key\":\"a\\\"b\\\\c\"}");
	}

	@Test
	public void shouldThrowWhenValueIsNull() {

		// act

		var thrown = catchThrowable(() -> JsonUtils.toJson(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("value is required");
	}
}
