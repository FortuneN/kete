package io.github.fortunen.kete.unittests.utils.postgresqlutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.PostgresqlUtils;

public class replaceInvalidCharactersTests {

	@Test
	public void shouldReplaceEveryNul() {

		// act

		var result = PostgresqlUtils.replaceInvalidCharacters("\0a\0\0b\0");

		// assert

		assertThat(result).isEqualTo("\uFFFDa\uFFFD\uFFFDb\uFFFD");
	}

	@Test
	public void shouldKeepEveryOtherCharacter() {

		// arrange

		var text = "a\u0001\u001B\n\\u0000 '\"; \uD83D\uDE00";

		// act

		var result = PostgresqlUtils.replaceInvalidCharacters(text);

		// assert

		assertThat(result).isEqualTo(text);
	}

	@Test
	public void shouldThrowWhenTextNull() {

		// act

		var thrown = catchThrowable(() -> PostgresqlUtils.replaceInvalidCharacters(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("text is required");
	}
}
