package io.github.fortunen.kete.unittests.eventmessage;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.Constants;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class operationTypeLowerCaseTests {

	@BeforeEach
	void setUp() {
		EventMessage.clearCache();
	}

	@Test
	void shouldReturnOperationTypeLowerCase() {

		// arrange

		var message = new EventMessage(null, null, null, null, null, null, Constants.EVENT, "CREATE", null);

		// act

		var result = message.operationTypeLowerCase();

		// assert

		assertThat(result).isEqualTo("create");
	}

	@Test
	void shouldReturnNullWhenOperationTypeIsNull() {

		// arrange

		var message = new EventMessage(null, null, null, null, null, null, Constants.EVENT, null, null);

		// act

		var result = message.operationTypeLowerCase();

		// assert

		assertThat(result).isNull();
	}

	@Test
	void shouldConvertTheLetterIInEveryLanguage() {

		// arrange

		var message = new EventMessage(null, null, null, null, null, null, null, "ACTION", null);

		// act

		var result = message.operationTypeLowerCase();

		// assert

		assertThat(result).isEqualTo("action");
	}
}
