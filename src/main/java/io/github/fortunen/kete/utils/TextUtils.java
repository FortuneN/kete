package io.github.fortunen.kete.utils;

import java.util.function.IntPredicate;

public final class TextUtils {

	private static final int REPLACEMENT_CHARACTER = 0xFFFD;

	private TextUtils() {}

	// a lone surrogate is one half of a character that needs two: it has no byte form, so UTF-8 cannot hold it

	public static String replaceLoneSurrogates(String text) {

		return replaceCharacters(text, TextUtils::isLoneSurrogate);
	}

	public static String replaceCharacters(String text, IntPredicate unwanted) {

		ValidationUtils.requireNonNull(text, "text is required");
		ValidationUtils.requireNonNull(unwanted, "unwanted is required");

		if (text.codePoints().noneMatch(unwanted)) {
			return text;
		}

		return text.codePoints()
			.map(character -> unwanted.test(character) ? REPLACEMENT_CHARACTER : character)
			.collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append)
			.toString();
	}

	// codePoints() joins complete pairs, so a surrogate that is still visible has no partner

	private static boolean isLoneSurrogate(int character) {

		return character >= Character.MIN_SURROGATE && character <= Character.MAX_SURROGATE;
	}
}
