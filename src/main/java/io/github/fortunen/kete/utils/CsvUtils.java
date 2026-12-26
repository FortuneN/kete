package io.github.fortunen.kete.utils;

public final class CsvUtils {

	private static final char NUL = '\0';
	private static final char REPLACEMENT_CHARACTER = '\uFFFD';

	private CsvUtils() {}

	// CSV has no way to escape a NUL, and readers such as PostgreSQL refuse the whole file because of it

	public static String replaceInvalidCharacters(String text) {

		return TextUtils.replaceLoneSurrogates(text).replace(NUL, REPLACEMENT_CHARACTER);
	}
}
