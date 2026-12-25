package io.github.fortunen.kete.unittests.eventmessage;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.IntStream;

import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.Constants;
import org.junit.jupiter.api.Test;

class realmPascalCaseTests {

	@Test
	void shouldReturnRealmPascalCase() {

		// arrange

		var message = new EventMessage("MASTER", null, null, null, null, null, Constants.EVENT, null, null);

		// act

		var result = message.realmPascalCase();

		// assert

		assertThat(result).isEqualTo("Master");
	}

	@Test
	void shouldReturnRealmPascalCaseMultiWord() {

		// arrange

		var message = new EventMessage("MY_REALM", null, null, null, null, null, Constants.EVENT, null, null);

		// act

		var result = message.realmPascalCase();

		// assert

		assertThat(result).isEqualTo("MyRealm");
	}

	@Test
	void shouldReturnNullWhenRealmIsNull() {

		// arrange

		var message = new EventMessage(null, null, null, null, null, null, Constants.EVENT, null, null);

		// act

		var result = message.realmPascalCase();

		// assert

		assertThat(result).isNull();
	}

	@Test
	void shouldReturnNullWhenRealmIsBlank() {

		// arrange

		var message = new EventMessage("   ", null, null, null, null, null, Constants.EVENT, null, null);

		// act

		var result = message.realmPascalCase();

		// assert

		assertThat(result).isNull();
	}

	@Test
	void shouldCacheAtMostThousandValues() {

		// arrange

		EventMessage.clearCache();
		var first = createMessage(0).realmPascalCase();
		IntStream.range(1, 1000).forEach(number -> createMessage(number).realmPascalCase());

		// act

		var whileCacheIsFull = createMessage(0).realmPascalCase();
		IntStream.range(1000, 2000).forEach(number -> createMessage(number).realmPascalCase());
		var afterThousandOthers = createMessage(0).realmPascalCase();

		// assert

		assertThat(whileCacheIsFull).isSameAs(first);
		assertThat(afterThousandOthers).isNotSameAs(first).isEqualTo("Realm0");
	}

	private static EventMessage createMessage(int number) {
		return new EventMessage("REALM_" + number, null, null, null, null, null, Constants.EVENT, null, null);
	}
}
