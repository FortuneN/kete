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
import io.lettuce.core.cluster.api.sync.RedisAdvancedClusterCommands;

@SuppressWarnings("unchecked")
public class verifyClusterConnectionTests {

	private RedisAdvancedClusterCommands<String, String> clusterCommands;

	@BeforeEach
	void setUp() {
		clusterCommands = mock(RedisAdvancedClusterCommands.class);
	}

	@Test
	public void shouldAcceptAServerThatAnswersThePing() {

		for (var answer : new String[] { "PONG", "pong" }) {

			// arrange

			when(clusterCommands.ping()).thenReturn(answer);

			// act

			var thrown = catchThrowable(() -> RedisUtils.verifyClusterConnection(clusterCommands));

			// assert

			assertThat(thrown).as(answer).isNull();
		}
	}

	@Test
	public void shouldAskOnlyOnce() {

		// arrange

		when(clusterCommands.ping()).thenReturn("PONG");

		// act

		RedisUtils.verifyClusterConnection(clusterCommands);

		// assert

		verify(clusterCommands).ping();
		verifyNoMoreInteractions(clusterCommands);
	}

	@Test
	public void shouldThrowForAnyOtherAnswerAndQuoteIt() {

		for (var answer : new String[] { null, "", "PONG ", "OK", "HTTP/1.1 400 Bad Request" }) {

			// arrange

			when(clusterCommands.ping()).thenReturn(answer);

			// act

			var thrown = catchThrowable(() -> RedisUtils.verifyClusterConnection(clusterCommands));

			// assert

			assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("Redis cluster connection test failed - expected PONG, got: " + answer);
		}
	}

	@Test
	public void shouldPassOnWhyThereIsNoAnswer() {

		// arrange

		var failure = new RedisCommandTimeoutException("Command timed out after 10 second(s)");
		when(clusterCommands.ping()).thenThrow(failure);

		// act

		var thrown = catchThrowable(() -> RedisUtils.verifyClusterConnection(clusterCommands));

		// assert

		assertThat(thrown).isSameAs(failure);
	}

	@Test
	public void shouldThrowWhenClusterCommandsNull() {

		// act

		var thrown = catchThrowable(() -> RedisUtils.verifyClusterConnection(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("clusterCommands is required");
	}
}
