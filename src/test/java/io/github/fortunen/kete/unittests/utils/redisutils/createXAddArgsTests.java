package io.github.fortunen.kete.unittests.utils.redisutils;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.RedisUtils;
import io.lettuce.core.XAddArgs;
import io.lettuce.core.codec.StringCodec;
import io.lettuce.core.protocol.CommandArgs;

public class createXAddArgsTests {

	// what stands between the name of the stream and the fields of the entry in XADD; * lets Redis choose the id

	private static String commandOf(XAddArgs xAddArgs) {

		var commandArgs = new CommandArgs<>(StringCodec.UTF8);

		xAddArgs.build(commandArgs);

		return commandArgs.toCommandString();
	}

	@Test
	public void shouldLetRedisTrimWhenItSuitsIt() {

		// act

		var xAddArgs = RedisUtils.createXAddArgs(10_000, true);

		// assert

		assertThat(commandOf(xAddArgs)).isEqualTo("MAXLEN ~ 10000 *");
	}

	@Test
	public void shouldTrimToTheExactLengthWhenAsked() {

		// act

		var xAddArgs = RedisUtils.createXAddArgs(10_000, false);

		// assert

		assertThat(commandOf(xAddArgs)).isEqualTo("MAXLEN 10000 *");
	}

	@Test
	public void shouldAcceptTheSmallestAndTheLargestLength() {

		// act

		var smallest = RedisUtils.createXAddArgs(1, false);
		var largest = RedisUtils.createXAddArgs(Long.MAX_VALUE, true);

		// assert

		assertThat(commandOf(smallest)).isEqualTo("MAXLEN 1 *");
		assertThat(commandOf(largest)).isEqualTo("MAXLEN ~ 9223372036854775807 *");
	}

	@Test
	public void shouldKeepEveryEntryWithoutALength() {

		for (var maxLen : new long[] { 0, -1, Long.MIN_VALUE }) {
			for (var approximateTrimming : new boolean[] { true, false }) {

				// act

				var xAddArgs = RedisUtils.createXAddArgs(maxLen, approximateTrimming);

				// assert

				assertThat(commandOf(xAddArgs)).isEqualTo("*");
			}
		}
	}
}
