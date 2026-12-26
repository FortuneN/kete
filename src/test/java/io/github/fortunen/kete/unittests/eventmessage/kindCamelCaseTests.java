package io.github.fortunen.kete.unittests.eventmessage;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.Constants;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class kindCamelCaseTests {

	@BeforeEach
	void setUp() {
		EventMessage.clearCache();
	}

	@Test
	void shouldReturnKindCamelCaseForEvent() {

		// arrange

		var message = new EventMessage(null, null, null, null, null, null, Constants.EVENT, null, null);

		// act

		var result = message.kindCamelCase();

		// assert

		assertThat(result).isEqualTo("event");
	}

	@Test
	void shouldReturnKindCamelCaseForAdminEvent() {

		// arrange

		var message = new EventMessage(null, null, null, null, null, null, Constants.ADMIN_EVENT, null, null);

		// act

		var result = message.kindCamelCase();

		// assert

		assertThat(result).isEqualTo("adminEvent");
	}

	@Test
	void shouldReturnNullWhenKindIsNull() {

		// arrange

		var message = new EventMessage(null, null, null, null, null, null, null, null, null);

		// act

		var result = message.kindCamelCase();

		// assert

		assertThat(result).isNull();
	}
}
