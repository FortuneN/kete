package io.github.fortunen.kete.unittests.eventmessage;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.IntStream;

import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.Constants;
import org.junit.jupiter.api.Test;

class realmUpperCaseTests {

	@Test
	void shouldReturnRealmUpperCase() {

		// arrange

		var message = new EventMessage("MASTER", null, null, null, null, null, Constants.EVENT, null, null);

		// act

		var result = message.realmUpperCase();

		// assert

		assertThat(result).isEqualTo("MASTER");
	}

	@Test
	void shouldReturnNullWhenRealmIsNull() {

		// arrange

		var message = new EventMessage(null, null, null, null, null, null, Constants.EVENT, null, null);

		// act

		var result = message.realmUpperCase();

		// assert

		assertThat(result).isNull();
	}

	@Test
	void shouldCacheAtMostThousandValues() {

		// arrange

		EventMessage.clearCache();
		var first = createMessage(0).realmUpperCase();
		IntStream.range(1, 1000).forEach(number -> createMessage(number).realmUpperCase());

		// act

		var whileCacheIsFull = createMessage(0).realmUpperCase();
		IntStream.range(1000, 2000).forEach(number -> createMessage(number).realmUpperCase());
		var afterThousandOthers = createMessage(0).realmUpperCase();

		// assert

		assertThat(whileCacheIsFull).isSameAs(first);
		assertThat(afterThousandOthers).isNotSameAs(first).isEqualTo("REALM_0");
	}

	private static EventMessage createMessage(int number) {
		return new EventMessage("realm_" + number, null, null, null, null, null, Constants.EVENT, null, null);
	}

	@Test
	void shouldConvertTheLetterIInEveryLanguage() {

		// arrange

		var message = new EventMessage("istanbul", null, null, null, null, null, null, null, null);

		// act

		var result = message.realmUpperCase();

		// assert

		assertThat(result).isEqualTo("ISTANBUL");
	}
}
