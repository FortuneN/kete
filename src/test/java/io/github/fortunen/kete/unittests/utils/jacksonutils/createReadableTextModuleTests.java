package io.github.fortunen.kete.unittests.utils.jacksonutils;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;

import io.github.fortunen.kete.utils.JacksonUtils;

public class createReadableTextModuleTests {

	@Test
	public void shouldReplaceHalfCharactersInNamesAndValues() throws Exception {

		// arrange

		var mapper = new ObjectMapper().registerModule(JacksonUtils.createReadableTextModule());

		// act

		var result = mapper.writeValueAsString(Map.of("name\uD800", "value\uDC00"));

		// assert

		assertThat(result).isEqualTo("{\"name\uFFFD\":\"value\uFFFD\"}");
	}

	@Test
	public void shouldNotChangeNumbersNullAndCompleteCharacters() throws Exception {

		// arrange

		var mapper = new ObjectMapper().registerModule(JacksonUtils.createReadableTextModule());
		var value = new Object[] { 1, true, null, "", "a\u0000\"\uD83D\uDE00", Map.of("\uD83D\uDE00", 2L) };

		// act

		var result = mapper.writeValueAsString(value);

		// assert

		assertThat(result).isEqualTo(new ObjectMapper().writeValueAsString(value));
	}
}
