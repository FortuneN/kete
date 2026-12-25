package io.github.fortunen.kete.unittests.eventmessage;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.IntStream;

import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.Constants;
import org.junit.jupiter.api.Test;

class realmCamelCaseTests {

	@Test
	void shouldReturnRealmCamelCase() {

		// arrange

		var message = new EventMessage("MASTER", null, null, null, null, null, Constants.EVENT, null, null);

		// act

		var result = message.realmCamelCase();

		// assert

		assertThat(result).isEqualTo("master");
	}

	@Test
	void shouldReturnRealmCamelCaseMultiWord() {

		// arrange

		var message = new EventMessage("MY_REALM", null, null, null, null, null, Constants.EVENT, null, null);

		// act

		var result = message.realmCamelCase();

		// assert

		assertThat(result).isEqualTo("myRealm");
	}

	@Test
	void shouldReturnNullWhenRealmIsNull() {

		// arrange

		var message = new EventMessage(null, null, null, null, null, null, Constants.EVENT, null, null);

		// act

		var result = message.realmCamelCase();

		// assert

		assertThat(result).isNull();
	}

	@Test
	void shouldReturnNullWhenRealmIsBlank() {

		// arrange

		var message = new EventMessage("   ", null, null, null, null, null, Constants.EVENT, null, null);

		// act

		var result = message.realmCamelCase();

		// assert

		assertThat(result).isNull();
	}

	@Test
	void shouldCacheAtMostThousandValues() {

		// arrange

		EventMessage.clearCache();
		var first = createMessage(0).realmCamelCase();
		IntStream.range(1, 1000).forEach(number -> createMessage(number).realmCamelCase());

		// act

		var whileCacheIsFull = createMessage(0).realmCamelCase();
		IntStream.range(1000, 2000).forEach(number -> createMessage(number).realmCamelCase());
		var afterThousandOthers = createMessage(0).realmCamelCase();

		// assert

		assertThat(whileCacheIsFull).isSameAs(first);
		assertThat(afterThousandOthers).isNotSameAs(first).isEqualTo("realm0");
	}

	private static EventMessage createMessage(int number) {
		return new EventMessage("REALM_" + number, null, null, null, null, null, Constants.EVENT, null, null);
	}
}
