package io.github.fortunen.kete.unittests.serializers.templateserializer;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.serializers.TemplateSerializer;

public class snakeToCamelCaseTests {

	@Test
	public void shouldConvertSnakeCaseToCamelCase() {

		// act

		var result = TemplateSerializer.snakeToCamelCase("redirect_uri");

		// assert

		assertThat(result).isEqualTo("redirectUri");
	}

	@Test
	public void shouldHandleMultipleUnderscores() {

		// act

		var result = TemplateSerializer.snakeToCamelCase("auth_session_state");

		// assert

		assertThat(result).isEqualTo("authSessionState");
	}

	@Test
	public void shouldReturnSameWhenNoCamelCase() {

		// act

		var result = TemplateSerializer.snakeToCamelCase("username");

		// assert

		assertThat(result).isEqualTo("username");
	}

	@Test
	public void shouldHandleNullInput() {

		// act

		var result = TemplateSerializer.snakeToCamelCase(null);

		// assert

		assertThat(result).isNull();
	}
}
