package io.github.fortunen.kete.unittests.utils.textutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.TextUtils;

public class replaceCharactersTests {

	@Test
	public void shouldReplaceUnwantedCharacters() {

		// arrange

		var text = "a-b\uD83D\uDE00-";

		// act

		var result = TextUtils.replaceCharacters(text, character -> character == '-');

		// assert

		assertThat(result).isEqualTo("a\uFFFDb\uD83D\uDE00\uFFFD");
	}

	@Test
	public void shouldSeeACompletePairAsOneCharacter() {

		// arrange

		var text = "a\uD83D\uDE00b";

		// act

		var result = TextUtils.replaceCharacters(text, character -> character == 0x1F600);

		// assert

		assertThat(result).isEqualTo("a\uFFFDb");
	}

	@Test
	public void shouldReturnTheSameInstanceWhenNothingIsUnwanted() {

		// arrange

		var text = "abc";

		// act

		var result = TextUtils.replaceCharacters(text, character -> false);

		// assert

		assertThat(result).isSameAs(text);
	}

	@Test
	public void shouldThrowWhenTextIsNull() {

		// act

		var thrown = catchThrowable(() -> TextUtils.replaceCharacters(null, character -> false));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("text is required");
	}

	@Test
	public void shouldThrowWhenUnwantedIsNull() {

		// act

		var thrown = catchThrowable(() -> TextUtils.replaceCharacters("abc", null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("unwanted is required");
	}
}
