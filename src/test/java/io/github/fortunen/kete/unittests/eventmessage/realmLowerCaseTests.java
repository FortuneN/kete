package io.github.fortunen.kete.unittests.eventmessage;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.IntStream;

import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.Constants;
import org.junit.jupiter.api.Test;

class realmLowerCaseTests {

	@Test
	void shouldReturnRealmLowerCase() {

		// arrange

		var message = new EventMessage("MASTER", null, null, null, null, null, Constants.EVENT, null, null);

		// act

		var result = message.realmLowerCase();

		// assert

		assertThat(result).isEqualTo("master");
	}

	@Test
	void shouldReturnNullWhenRealmIsNull() {

		// arrange

		var message = new EventMessage(null, null, null, null, null, null, Constants.EVENT, null, null);

		// act

		var result = message.realmLowerCase();

		// assert

		assertThat(result).isNull();
	}

	@Test
	void shouldReturnNullWhenRealmIsBlank() {

		// arrange

		var message = new EventMessage("   ", null, null, null, null, null, Constants.EVENT, null, null);

		// act

		var result = message.realmLowerCase();

		// assert

		assertThat(result).isNull();
	}

	@Test
	void shouldCacheAtMostThousandValues() {

		// arrange

		EventMessage.clearCache();
		var first = createMessage(0).realmLowerCase();
		IntStream.range(1, 1000).forEach(number -> createMessage(number).realmLowerCase());

		// act

		var whileCacheIsFull = createMessage(0).realmLowerCase();
		IntStream.range(1000, 2000).forEach(number -> createMessage(number).realmLowerCase());
		var afterThousandOthers = createMessage(0).realmLowerCase();

		// assert

		assertThat(whileCacheIsFull).isSameAs(first);
		assertThat(afterThousandOthers).isNotSameAs(first).isEqualTo("realm_0");
	}

	private static EventMessage createMessage(int number) {
		return new EventMessage("REALM_" + number, null, null, null, null, null, Constants.EVENT, null, null);
	}

	@Test
	void shouldConvertTheLetterIInEveryLanguage() {

		// arrange

		var message = new EventMessage("ISTANBUL", null, null, null, null, null, null, null, null);

		// act

		var result = message.realmLowerCase();

		// assert

		assertThat(result).isEqualTo("istanbul");
	}
}
