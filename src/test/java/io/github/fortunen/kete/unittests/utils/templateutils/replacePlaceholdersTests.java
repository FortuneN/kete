package io.github.fortunen.kete.unittests.utils.templateutils;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.TemplateUtils;

public class replacePlaceholdersTests {

	@Test
	public void shouldReplaceEveryPlaceholder() {

		// act

		var result = TemplateUtils.replacePlaceholders("persistent://public/ns-${realmLowerCase}/${eventTypeLowerCase}", "kete");

		// assert

		assertThat(result).isEqualTo("persistent://public/ns-kete/kete");
	}

	@Test
	public void shouldInsertValueLiterally() {

		// act

		var result = TemplateUtils.replacePlaceholders("events-${realmLowerCase}", "$1\\");

		// assert

		assertThat(result).isEqualTo("events-$1\\");
	}

	@Test
	public void shouldReturnTemplateWithoutPlaceholdersUnchanged() {

		// act

		var result = TemplateUtils.replacePlaceholders("events", "kete");

		// assert

		assertThat(result).isEqualTo("events");
	}

	@Test
	public void shouldReturnNullForNullTemplate() {

		// act

		var result = TemplateUtils.replacePlaceholders(null, "kete");

		// assert

		assertThat(result).isNull();
	}
}
