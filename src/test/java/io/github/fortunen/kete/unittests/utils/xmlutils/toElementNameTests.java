package io.github.fortunen.kete.unittests.utils.xmlutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import io.github.fortunen.kete.utils.XmlUtils;
import org.junit.jupiter.api.Test;

public class toElementNameTests {

	@Test
	public void shouldReturnSameNameWhenValid() {

		// arrange

		var names = new String[] { "auth_method", "updated_first.name", "updated-email", "_x1", "a:b", "pr\u00E9nom" };

		for (var name : names) {

			// act

			var result = XmlUtils.toElementName(name);

			// assert

			assertThat(result).isSameAs(name);
		}
	}

	@Test
	public void shouldReplaceInvalidCharacters() {

		// act

		var result = XmlUtils.toElementName("my key/<a>&\u0001");

		// assert

		assertThat(result).isEqualTo("my_key__a___");
	}

	@Test
	public void shouldPrefixNamesThatStartWithADigitDotOrDash() {

		// act & assert

		assertThat(XmlUtils.toElementName("1key")).isEqualTo("_1key");
		assertThat(XmlUtils.toElementName(".key")).isEqualTo("_.key");
		assertThat(XmlUtils.toElementName("-key")).isEqualTo("_-key");
	}

	@Test
	public void shouldReplaceInvalidFirstCharacter() {

		// act

		var result = XmlUtils.toElementName(" key");

		// assert

		assertThat(result).isEqualTo("_key");
	}

	@Test
	public void shouldReturnUnderscoreWhenEmpty() {

		// act

		var result = XmlUtils.toElementName("");

		// assert

		assertThat(result).isEqualTo("_");
	}

	@Test
	public void shouldThrowWhenNameIsNull() {

		// act

		var thrown = catchThrowable(() -> XmlUtils.toElementName(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("name is required");
	}

	@Test
	public void shouldKeepTheFirstAndLastLetterAndDigit() {

		// act

		var result = XmlUtils.toElementName("AZaz09");

		// assert

		assertThat(result).isEqualTo("AZaz09");
	}
}
