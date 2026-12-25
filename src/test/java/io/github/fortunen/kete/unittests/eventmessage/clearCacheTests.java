package io.github.fortunen.kete.unittests.eventmessage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.Constants;
import org.junit.jupiter.api.Test;

class clearCacheTests {

	@Test
	void shouldClearCacheWithoutException() {

		// arrange

		var message = new EventMessage("TEST", null, null, "LOGIN", null, null, Constants.EVENT, null, Constants.SUCCESS);

		// populate caches
		message.realmLowerCase();
		message.realmUpperCase();
		message.eventTypeLowerCase();
		message.eventTypeUpperCase();
		message.kindKebabCase();
		message.kindPascalCase();
		message.kindCamelCase();

		// act & assert

		assertThatCode(() -> EventMessage.clearCache()).doesNotThrowAnyException();
	}

	@Test
	void shouldClearCacheWhenEmpty() {

		// act & assert

		assertThatCode(() -> EventMessage.clearCache()).doesNotThrowAnyException();
	}

	@Test
	void shouldForgetEveryCachedConversion() {

		// arrange

		var message = new EventMessage("REALM_A", null, null, "login_a", null, null, Constants.EVENT, null, null);
		var lowerCase = message.realmLowerCase();
		var upperCase = message.eventTypeUpperCase();
		var kebabCase = message.realmKebabCase();
		var pascalCase = message.realmPascalCase();
		var camelCase = message.realmCamelCase();
		var bytes = message.eventTypeBytes();

		// act

		EventMessage.clearCache();

		// assert

		assertThat(message.realmLowerCase()).isEqualTo("realm_a").isNotSameAs(lowerCase);
		assertThat(message.eventTypeUpperCase()).isEqualTo("LOGIN_A").isNotSameAs(upperCase);
		assertThat(message.realmKebabCase()).isEqualTo("realm-a").isNotSameAs(kebabCase);
		assertThat(message.realmPascalCase()).isEqualTo("RealmA").isNotSameAs(pascalCase);
		assertThat(message.realmCamelCase()).isEqualTo("realmA").isNotSameAs(camelCase);
		assertThat(message.eventTypeBytes()).isEqualTo("login_a".getBytes()).isNotSameAs(bytes);
	}
}
