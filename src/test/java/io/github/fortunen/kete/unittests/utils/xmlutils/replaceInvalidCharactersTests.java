package io.github.fortunen.kete.unittests.utils.xmlutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import io.github.fortunen.kete.utils.XmlUtils;
import org.junit.jupiter.api.Test;

public class replaceInvalidCharactersTests {

	@Test
	public void shouldReturnSameTextWhenAllCharactersAreValid() {

		// arrange

		var text = "tab\t line\r\n <tag> & \"quote\" \u00E9 \uD83D\uDE00";

		// act

		var result = XmlUtils.replaceInvalidCharacters(text);

		// assert

		assertThat(result).isSameAs(text);
	}

	@Test
	public void shouldReplaceControlCharacters() {

		// act

		var result = XmlUtils.replaceInvalidCharacters("\u0000a\u0001b\u001F");

		// assert

		assertThat(result).isEqualTo("\uFFFDa\uFFFDb\uFFFD");
	}

	@Test
	public void shouldReplaceHalfSurrogatePairsAndNonCharacters() {

		// act

		var result = XmlUtils.replaceInvalidCharacters("a\uD83Db\uDE00c\uFFFEd\uFFFF");

		// assert

		assertThat(result).isEqualTo("a\uFFFDb\uFFFDc\uFFFDd\uFFFD");
	}

	@Test
	public void shouldReturnEmptyTextWhenEmpty() {

		// act

		var result = XmlUtils.replaceInvalidCharacters("");

		// assert

		assertThat(result).isEmpty();
	}

	@Test
	public void shouldThrowWhenTextIsNull() {

		// act

		var thrown = catchThrowable(() -> XmlUtils.replaceInvalidCharacters(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("text is required");
	}

	@Test
	public void shouldKeepTheFirstAndLastCharacterOfEachValidRange() {

		// arrange

		var text = "\u0020\uD7FF\uE000\uFFFD" + Character.toString(0x10000) + Character.toString(0x10FFFF);

		// act

		var result = XmlUtils.replaceInvalidCharacters(text);

		// assert

		assertThat(result).isSameAs(text);
	}
}
