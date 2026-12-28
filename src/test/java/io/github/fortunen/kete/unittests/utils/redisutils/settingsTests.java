package io.github.fortunen.kete.unittests.utils.redisutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.RedisUtils;

public class settingsTests {

	private static RedisUtils.Settings create(String clientName, int commandTimeoutSeconds, int connectionTimeoutSeconds) {
		return new RedisUtils.Settings(null, 0, 0, false, null, null, clientName, commandTimeoutSeconds, connectionTimeoutSeconds);
	}

	// which of the others are needed depends on the mode

	@Test
	public void shouldAcceptSettingsWithoutHostAndCredentialsAndTimeoutsOfZero() {

		// act

		var settings = create("", 0, 0);

		// assert

		assertThat(settings).isEqualTo(new RedisUtils.Settings(null, 0, 0, false, null, null, "", 0, 0));
	}

	@Test
	public void shouldThrowWhenClientNameNull() {

		// act

		var thrown = catchThrowable(() -> create(null, 7, 3));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("clientName is required");
	}

	@Test
	public void shouldThrowWhenATimeoutIsNegative() {

		for (var negative : new int[] { -1, Integer.MIN_VALUE }) {

			// act

			var commandTimeout = catchThrowable(() -> create("kete", negative, 3));
			var connectionTimeout = catchThrowable(() -> create("kete", 7, negative));

			// assert

			assertThat(commandTimeout).isInstanceOf(IllegalStateException.class).hasMessage("commandTimeoutSeconds must be non-negative");
			assertThat(connectionTimeout).isInstanceOf(IllegalStateException.class).hasMessage("connectionTimeoutSeconds must be non-negative");
		}
	}
}
