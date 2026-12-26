package io.github.fortunen.kete.unittests.utils.csvutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.testutils.HostileTextUtils;
import io.github.fortunen.kete.utils.CsvUtils;

public class replaceInvalidCharactersTests {

	@Test
	public void shouldReplaceEveryNul() {

		// act

		var result = CsvUtils.replaceInvalidCharacters("\u0000a\u0000\u0000b\u0000");

		// assert

		assertThat(result).isEqualTo("\uFFFDa\uFFFD\uFFFDb\uFFFD");
	}

	@Test
	public void shouldReplaceEveryHalfCharacter() {

		// arrange

		var texts = HostileTextUtils.createBrokenTexts();

		// act

		var results = texts.keySet().stream().map(CsvUtils::replaceInvalidCharacters).toList();

		// assert

		assertThat(results).isEqualTo(List.copyOf(texts.values()));
	}

	@Test
	public void shouldReturnSameTextWhenAllCharactersAreValid() {

		// arrange

		var text = "\u0001\t\r\n\u001B\u001F \"a\",b;c \u007F\u0085\u2028\uFEFF\uFFFE \uD83D\uDE00";

		// act

		var result = CsvUtils.replaceInvalidCharacters(text);

		// assert

		assertThat(result).isSameAs(text);
	}

	@Test
	public void shouldThrowWhenTextIsNull() {

		// act

		var thrown = catchThrowable(() -> CsvUtils.replaceInvalidCharacters(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("text is required");
	}
}
