package io.github.fortunen.kete.unittests.utils.postgresqlutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.PostgresqlUtils;

public class replaceInvalidJsonEscapesTests {

	private static void shouldBecome(String json, String expected) {

		// act

		var result = PostgresqlUtils.replaceInvalidJsonEscapes(json);

		// assert

		assertThat(result).isEqualTo(expected);
	}

	@Test
	public void shouldReplaceAnEscapedNul() {
		shouldBecome("{\"a\\u0000\":\"\\u0000\\u0000b\"}", "{\"a\\ufffd\":\"\\ufffd\\ufffdb\"}");
	}

	@Test
	public void shouldReplaceAHighSurrogateWithoutItsPartner() {
		shouldBecome("\"\\uD800\\uD83Db\\udbff\\n\"", "\"\\ufffd\\ufffdb\\ufffd\\n\"");
	}

	@Test
	public void shouldReplaceALowSurrogateWithoutItsPartner() {
		shouldBecome("\"\\uDC00a\\udfff\"", "\"\\ufffda\\ufffd\"");
	}

	@Test
	public void shouldReplaceSurrogatesInTheWrongOrder() {
		shouldBecome("\"\\uDE00\\uD83D\"", "\"\\ufffd\\ufffd\"");
	}

	@Test
	public void shouldKeepACompletePairNextToBrokenOnes() {
		shouldBecome("\"\\uD83D\\uD83D\\uDE00\\uDE00\"", "\"\\ufffd\\uD83D\\uDE00\\ufffd\"");
	}

	@Test
	public void shouldKeepCompletePairsAtTheEdgesOfTheirRange() {
		shouldBecome("\"\\uD800\\uDC00\\udbff\\udfff\"", "\"\\uD800\\uDC00\\udbff\\udfff\"");
	}

	@Test
	public void shouldKeepEscapesNextToTheSurrogateRange() {
		shouldBecome("\"\\ud7ff\\ue000\\u0001\\u0010\"", "\"\\ud7ff\\ue000\\u0001\\u0010\"");
	}

	@Test
	public void shouldKeepTextThatOnlyLooksLikeAnEscape() {

		// a backslash typed by a user is written as two, so what follows the second one is plain text

		shouldBecome("\"\\\\u0000 \\\\\\u0000 \\\\ud800\"", "\"\\\\u0000 \\\\\\ufffd \\\\ud800\"");
	}

	@Test
	public void shouldKeepOtherTextAsItIs() {
		shouldBecome("{\"a\":\"\\\"\\\\\\/\\b\\f\\n\\r\\t $1 \uD83D\uDE00\",\"n\":1.10}", "{\"a\":\"\\\"\\\\\\/\\b\\f\\n\\r\\t $1 \uD83D\uDE00\",\"n\":1.10}");
	}

	@Test
	public void shouldThrowWhenJsonNull() {

		// act

		var thrown = catchThrowable(() -> PostgresqlUtils.replaceInvalidJsonEscapes(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("json is required");
	}
}
