package io.github.fortunen.kete.unittests.utils.textutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.testutils.HostileTextUtils;
import io.github.fortunen.kete.utils.TextUtils;

public class replaceLoneSurrogatesTests {

	@Test
	public void shouldReturnTheSameTextWhenEveryCharacterIsComplete() {

		// arrange

		var texts = HostileTextUtils.createTexts();

		// act

		var results = texts.stream().map(TextUtils::replaceLoneSurrogates).toList();

		// assert

		assertThat(results).isEqualTo(texts);
	}

	@Test
	public void shouldReplaceEveryHalfCharacter() {

		// arrange

		var texts = HostileTextUtils.createBrokenTexts();

		// act

		var results = texts.keySet().stream().map(TextUtils::replaceLoneSurrogates).toList();

		// assert

		assertThat(results).isEqualTo(List.copyOf(texts.values()));
	}

	@Test
	public void shouldReplaceTheFirstAndTheLastSurrogate() {

		// arrange

		var text = "\uD7FF|\uD800|\uDFFF|\uE000";

		// act

		var result = TextUtils.replaceLoneSurrogates(text);

		// assert

		assertThat(result).isEqualTo("\uD7FF|\uFFFD|\uFFFD|\uE000");
	}

	@Test
	public void shouldThrowWhenTextIsNull() {

		// act

		var thrown = catchThrowable(() -> TextUtils.replaceLoneSurrogates(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("text is required");
	}
}
