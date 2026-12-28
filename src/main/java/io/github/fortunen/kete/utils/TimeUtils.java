package io.github.fortunen.kete.utils;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

public final class TimeUtils {

	private TimeUtils() {}

	// for the clients that count in int milliseconds, which end after almost 25 days: a longer time means that maximum, not a negative number

	public static int toMillis(long seconds) {
		return (int) Math.min(TimeUnit.SECONDS.toMillis(seconds), Integer.MAX_VALUE);
	}

	public static int toMillis(Duration duration) {

		ValidationUtils.requireNonNull(duration, "duration is required");

		return (int) Math.min(duration.toMillis(), Integer.MAX_VALUE);
	}
}
