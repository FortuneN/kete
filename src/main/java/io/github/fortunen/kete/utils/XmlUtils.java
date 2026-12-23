package io.github.fortunen.kete.utils;

public final class XmlUtils {

	private static final int REPLACEMENT_CHARACTER = 0xFFFD;

	private XmlUtils() {}

	// XML 1.0 has no way to write most control characters or half of a surrogate pair, not even escaped

	public static String replaceInvalidCharacters(String text) {

		ValidationUtils.requireNonNull(text, "text is required");

		if (text.codePoints().allMatch(XmlUtils::isValidCharacter)) {
			return text;
		}

		return text.codePoints()
			.map(character -> isValidCharacter(character) ? character : REPLACEMENT_CHARACTER)
			.collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append)
			.toString();
	}

	// names that are already valid are returned as they are

	public static String toElementName(String name) {

		ValidationUtils.requireNonNull(name, "name is required");

		if (name.isEmpty()) {
			return "_";
		}

		var startsValid = isValidNameStart(name.codePointAt(0));

		if (startsValid && name.codePoints().allMatch(XmlUtils::isValidNameCharacter)) {
			return name;
		}

		var result = new StringBuilder();

		if (!startsValid && isValidNameCharacter(name.codePointAt(0))) {
			result.append('_');
		}

		name.codePoints().forEach(character -> result.appendCodePoint(isValidNameCharacter(character) ? character : '_'));

		return result.toString();
	}

	private static boolean isValidCharacter(int character) {

		return character == 0x9 || character == 0xA || character == 0xD || isBetween(character, 0x20, 0xD7FF) || isBetween(character, 0xE000, 0xFFFD) || isBetween(character, 0x10000, 0x10FFFF);
	}

	private static boolean isValidNameStart(int character) {

		return character == ':' || character == '_' || isBetween(character, 'A', 'Z') || isBetween(character, 'a', 'z')
			|| isBetween(character, 0xC0, 0xD6) || isBetween(character, 0xD8, 0xF6) || isBetween(character, 0xF8, 0x2FF)
			|| isBetween(character, 0x370, 0x37D) || isBetween(character, 0x37F, 0x1FFF) || isBetween(character, 0x200C, 0x200D)
			|| isBetween(character, 0x2070, 0x218F) || isBetween(character, 0x2C00, 0x2FEF) || isBetween(character, 0x3001, 0xD7FF)
			|| isBetween(character, 0xF900, 0xFDCF) || isBetween(character, 0xFDF0, 0xFFFD) || isBetween(character, 0x10000, 0xEFFFF);
	}

	private static boolean isValidNameCharacter(int character) {

		return isValidNameStart(character) || character == '-' || character == '.' || character == 0xB7
			|| isBetween(character, '0', '9') || isBetween(character, 0x300, 0x36F) || isBetween(character, 0x203F, 0x2040);
	}

	private static boolean isBetween(int character, int first, int last) {

		return character >= first && character <= last;
	}
}
