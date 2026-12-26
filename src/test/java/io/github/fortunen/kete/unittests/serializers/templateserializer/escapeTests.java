package io.github.fortunen.kete.unittests.serializers.templateserializer;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.serializers.TemplateSerializer;

public class escapeTests {

	// region json / json-encode

	@Test
	public void shouldEscapeJsonQuotes() {

		// act

		var result = TemplateSerializer.escape("he said \"hello\"", "json");

		// assert

		assertThat(result).isEqualTo("he said \\\"hello\\\"");
	}

	@Test
	public void shouldEscapeJsonBackslash() {

		// act

		var result = TemplateSerializer.escape("path\\to\\file", "json");

		// assert

		assertThat(result).isEqualTo("path\\\\to\\\\file");
	}

	@Test
	public void shouldEscapeJsonNewline() {

		// act

		var result = TemplateSerializer.escape("line1\nline2", "json");

		// assert

		assertThat(result).isEqualTo("line1\\nline2");
	}

	@Test
	public void shouldEscapeJsonTab() {

		// act

		var result = TemplateSerializer.escape("col1\tcol2", "json");

		// assert

		assertThat(result).isEqualTo("col1\\tcol2");
	}

	@Test
	public void shouldEscapeJsonCarriageReturn() {

		// act

		var result = TemplateSerializer.escape("line1\rline2", "json");

		// assert

		assertThat(result).isEqualTo("line1\\rline2");
	}

	@Test
	public void shouldEscapeJsonBackspace() {

		// act

		var result = TemplateSerializer.escape("back\bspace", "json");

		// assert

		assertThat(result).isEqualTo("back\\bspace");
	}

	@Test
	public void shouldEscapeJsonFormFeed() {

		// act

		var result = TemplateSerializer.escape("form\ffeed", "json");

		// assert

		assertThat(result).isEqualTo("form\\ffeed");
	}

	@Test
	public void shouldEscapeJsonControlCharacter() {

		// act

		var result = TemplateSerializer.escape("null\u0000char", "json");

		// assert

		assertThat(result).isEqualTo("null\\u0000char");
	}

	@Test
	public void shouldHandleJsonEncodeAlias() {

		// act

		var result = TemplateSerializer.escape("\"test\"", "json-encode");

		// assert

		assertThat(result).isEqualTo("\\\"test\\\"");
	}

	// endregion

	// region xml / xml-encode

	@Test
	public void shouldEscapeXmlAmpersand() {

		// act

		var result = TemplateSerializer.escape("a&b", "xml");

		// assert

		assertThat(result).isEqualTo("a&amp;b");
	}

	@Test
	public void shouldEscapeXmlLessThan() {

		// act

		var result = TemplateSerializer.escape("a<b", "xml");

		// assert

		assertThat(result).isEqualTo("a&lt;b");
	}

	@Test
	public void shouldEscapeXmlGreaterThan() {

		// act

		var result = TemplateSerializer.escape("a>b", "xml");

		// assert

		assertThat(result).isEqualTo("a&gt;b");
	}

	@Test
	public void shouldEscapeXmlDoubleQuote() {

		// act

		var result = TemplateSerializer.escape("a\"b", "xml");

		// assert

		assertThat(result).isEqualTo("a&quot;b");
	}

	@Test
	public void shouldEscapeXmlSingleQuote() {

		// act

		var result = TemplateSerializer.escape("a'b", "xml");

		// assert

		assertThat(result).isEqualTo("a&apos;b");
	}

	@Test
	public void shouldReplaceCharactersXmlDoesNotAllow() {

		// act

		var result = TemplateSerializer.escape("a\u0000b\u001Bc\uFFFEd\uD800e\uD83D\uDE00\t<", "xml");

		// assert

		assertThat(result).isEqualTo("a\uFFFDb\uFFFDc\uFFFDd\uFFFDe\uD83D\uDE00\t&lt;");
	}

	@Test
	public void shouldHandleXmlEncodeAlias() {

		// act

		var result = TemplateSerializer.escape("<tag>", "xml-encode");

		// assert

		assertThat(result).isEqualTo("&lt;tag&gt;");
	}

	// endregion

	// region url / url-encode

	@Test
	public void shouldUrlEncodeSpaces() {

		// act

		var result = TemplateSerializer.escape("hello world", "url");

		// assert

		assertThat(result).isEqualTo("hello+world");
	}

	@Test
	public void shouldUrlEncodeSpecialChars() {

		// act

		var result = TemplateSerializer.escape("a=b&c=d", "url");

		// assert

		assertThat(result).isEqualTo("a%3Db%26c%3Dd");
	}

	@Test
	public void shouldHandleUrlEncodeAlias() {

		// act

		var result = TemplateSerializer.escape("hello world", "url-encode");

		// assert

		assertThat(result).isEqualTo("hello+world");
	}

	// endregion

	// region csv / csv-quote

	@Test
	public void shouldCsvQuoteWhenContainsComma() {

		// act

		var result = TemplateSerializer.escape("a,b", "csv");

		// assert

		assertThat(result).isEqualTo("\"a,b\"");
	}

	@Test
	public void shouldCsvQuoteWhenContainsDoubleQuote() {

		// act

		var result = TemplateSerializer.escape("he said \"hi\"", "csv");

		// assert

		assertThat(result).isEqualTo("\"he said \"\"hi\"\"\"");
	}

	@Test
	public void shouldCsvQuoteWhenContainsNewline() {

		// act

		var result = TemplateSerializer.escape("line1\nline2", "csv");

		// assert

		assertThat(result).isEqualTo("\"line1\nline2\"");
	}

	@Test
	public void shouldNotCsvQuoteSimpleValue() {

		// act

		var result = TemplateSerializer.escape("simple", "csv");

		// assert

		assertThat(result).isEqualTo("simple");
	}

	@Test
	public void shouldHandleCsvQuoteAlias() {

		// act

		var result = TemplateSerializer.escape("a,b", "csv-quote");

		// assert

		assertThat(result).isEqualTo("\"a,b\"");
	}

	// endregion

	// region b64 / base64

	@Test
	public void shouldBase64Encode() {

		// act

		var result = TemplateSerializer.escape("hello", "b64");

		// assert

		assertThat(result).isEqualTo("aGVsbG8=");
	}

	@Test
	public void shouldHandleBase64Alias() {

		// act

		var result = TemplateSerializer.escape("hello", "base64");

		// assert

		assertThat(result).isEqualTo("aGVsbG8=");
	}

	// endregion

	// region none

	@Test
	public void shouldPassthroughWithNone() {

		// act

		var result = TemplateSerializer.escape("<\"test\">&", "none");

		// assert

		assertThat(result).isEqualTo("<\"test\">&");
	}

	// endregion

	// region null/edge cases

	@Test
	public void shouldReturnEmptyStringForNull() {

		// act

		var result = TemplateSerializer.escape(null, "json");

		// assert

		assertThat(result).isEmpty();
	}

	@Test
	public void shouldPassthroughForUnknownFilter() {

		// act

		var result = TemplateSerializer.escape("test", "unknown-filter");

		// assert

		assertThat(result).isEqualTo("test");
	}

	@Test
	public void shouldHandleEmptyString() {

		// act

		var result = TemplateSerializer.escape("", "json");

		// assert

		assertThat(result).isEmpty();
	}

	// endregion
}
