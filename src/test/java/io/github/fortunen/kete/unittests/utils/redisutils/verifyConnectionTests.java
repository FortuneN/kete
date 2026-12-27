package io.github.fortunen.kete.unittests.utils.redisutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.RedisUtils;
import io.lettuce.core.RedisCommandTimeoutException;
import io.lettuce.core.api.sync.RedisCommands;

@SuppressWarnings("unchecked")
public class verifyConnectionTests {

	private RedisCommands<String, String> commands;

	@BeforeEach
	void setUp() {
		commands = mock(RedisCommands.class);
	}

	@Test
	public void shouldAcceptAServerThatAnswersThePing() {

		for (var answer : new String[] { "PONG", "pong" }) {

			// arrange

			when(commands.ping()).thenReturn(answer);

			// act

			var thrown = catchThrowable(() -> RedisUtils.verifyConnection(commands));

			// assert

			assertThat(thrown).as(answer).isNull();
		}
	}

	@Test
	public void shouldAskOnlyOnce() {

		// arrange

		when(commands.ping()).thenReturn("PONG");

		// act

		RedisUtils.verifyConnection(commands);

		// assert

		verify(commands).ping();
		verifyNoMoreInteractions(commands);
	}

	@Test
	public void shouldThrowForAnyOtherAnswerAndQuoteIt() {

		for (var answer : new String[] { null, "", "PONG ", "OK", "HTTP/1.1 400 Bad Request" }) {

			// arrange

			when(commands.ping()).thenReturn(answer);

			// act

			var thrown = catchThrowable(() -> RedisUtils.verifyConnection(commands));

			// assert

			assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("Redis connection test failed - expected PONG, got: " + answer);
		}
	}

	@Test
	public void shouldPassOnWhyThereIsNoAnswer() {

		// arrange

		var failure = new RedisCommandTimeoutException("Command timed out after 10 second(s)");
		when(commands.ping()).thenThrow(failure);

		// act

		var thrown = catchThrowable(() -> RedisUtils.verifyConnection(commands));

		// assert

		assertThat(thrown).isSameAs(failure);
	}

	@Test
	public void shouldThrowWhenCommandsNull() {

		// act

		var thrown = catchThrowable(() -> RedisUtils.verifyConnection(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("commands is required");
	}
}
