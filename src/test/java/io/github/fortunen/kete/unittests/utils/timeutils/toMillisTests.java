package io.github.fortunen.kete.unittests.utils.timeutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.TimeUtils;

public class toMillisTests {

	@Test
	public void shouldConvertSecondsToMilliseconds() {

		// act & assert

		assertThat(TimeUtils.toMillis(0)).isZero();
		assertThat(TimeUtils.toMillis(1)).isEqualTo(1000);
		assertThat(TimeUtils.toMillis(2_147_483)).isEqualTo(2_147_483_000);
	}

	// the clients count in int: a longer time would become a negative or a very short one

	@Test
	public void shouldReturnTheLongestTimeForEverythingLonger() {

		for (var seconds : new long[] { 2_147_484, 4_294_968, Integer.MAX_VALUE, Long.MAX_VALUE }) {

			// act

			var millis = TimeUtils.toMillis(seconds);

			// assert

			assertThat(millis).as(String.valueOf(seconds)).isEqualTo(Integer.MAX_VALUE);
		}
	}

	@Test
	public void shouldKeepNegativeTimes() {

		// act & assert

		assertThat(TimeUtils.toMillis(-1)).isEqualTo(-1000);
	}

	@Test
	public void shouldConvertADuration() {

		// act & assert

		assertThat(TimeUtils.toMillis(Duration.ZERO)).isZero();
		assertThat(TimeUtils.toMillis(Duration.ofMillis(500))).isEqualTo(500);
		assertThat(TimeUtils.toMillis(Duration.ofMillis(Integer.MAX_VALUE))).isEqualTo(Integer.MAX_VALUE);
		assertThat(TimeUtils.toMillis(Duration.ofMillis(Integer.MAX_VALUE + 1L))).isEqualTo(Integer.MAX_VALUE);
		assertThat(TimeUtils.toMillis(Duration.ofSeconds(Integer.MAX_VALUE))).isEqualTo(Integer.MAX_VALUE);
	}

	@Test
	public void shouldThrowWhenDurationNull() {

		// act

		var thrown = catchThrowable(() -> TimeUtils.toMillis(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("duration is required");
	}
}
