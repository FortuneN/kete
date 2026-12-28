package io.github.fortunen.kete.unittests.utils.headerutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.slf4j.Logger;

import io.github.fortunen.kete.utils.HeaderUtils;

public class warnAboutLostCharactersTests {

	// the value may be a secret, so the warning must not contain it

	@Test
	public void shouldNameEachHeaderWithCharactersOutsideAscii() {

		// arrange

		var log = mock(Logger.class);

		// act

		HeaderUtils.warnAboutLostCharacters(Map.of("X-City", "K\u00F6ln", "X-Emoji", "\uD83D\uDE00", "X-First", "\u0080", "X-Source", "keycloak").entrySet(), log);

		// assert

		for (var name : new String[] { "X-City", "X-Emoji", "X-First" }) {
			verify(log).warn("The value of the header '{}' has characters outside ASCII, which arrive as '?'", name);
		}

		verifyNoMoreInteractions(log);
	}

	@Test
	public void shouldSayNothingAboutAscii() {

		// arrange

		var log = mock(Logger.class);

		// act

		HeaderUtils.warnAboutLostCharacters(Map.of("X-Text", " \t~\u007F\"?", "X-Empty", "").entrySet(), log);
		HeaderUtils.warnAboutLostCharacters(Set.of(), log);

		// assert

		verifyNoInteractions(log);
	}

	@Test
	public void shouldThrowWhenAnArgumentIsNull() {

		// act

		var withoutHeaders = catchThrowable(() -> HeaderUtils.warnAboutLostCharacters(null, mock(Logger.class)));
		var withoutLog = catchThrowable(() -> HeaderUtils.warnAboutLostCharacters(Set.of(), null));

		// assert

		assertThat(withoutHeaders).isInstanceOf(IllegalStateException.class).hasMessage("customHeaders is required");
		assertThat(withoutLog).isInstanceOf(IllegalStateException.class).hasMessage("log is required");
	}
}
