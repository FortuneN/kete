package io.github.fortunen.kete.unittests.utils.awsutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.AwsUtils;

public class createStaticAttributesTests {

	private static final Function<String, String> CREATE_ATTRIBUTE = value -> "<" + value + ">";

	private MapConfiguration configure(Map<String, Object> attributes) {
		return new MapConfiguration(new HashMap<>(attributes));
	}

	@Test
	public void shouldReturnTheConfiguredAttributesAndTheCustomHeaders() {

		// arrange

		var attributes = configure(Map.of("environment", " production ", "team.name", "identity"));
		var customHeaders = Map.of("x-source", "keycloak").entrySet();

		// act

		var result = AwsUtils.createStaticAttributes(attributes, customHeaders, CREATE_ATTRIBUTE);

		// assert

		assertThat(result).isEqualTo(Map.of("environment", "<production>", "team.name", "<identity>", "x-source", "<keycloak>"));
	}

	@Test
	public void shouldPreferACustomHeaderToAnAttributeWithItsName() {

		// arrange

		var attributes = configure(Map.of("source", "attribute", "other", "attribute"));
		var customHeaders = Map.of("source", "header").entrySet();

		// act

		var result = AwsUtils.createStaticAttributes(attributes, customHeaders, CREATE_ATTRIBUTE);

		// assert

		assertThat(result).isEqualTo(Map.of("source", "<header>", "other", "<attribute>"));
	}

	@Test
	public void shouldLeaveOutBlankAttributes() {

		// arrange - AWS refuses a message with an empty attribute

		var attributes = configure(Map.of("empty", "", "blank", " \t\n ", "kept", "value"));

		// act

		var result = AwsUtils.createStaticAttributes(attributes, Set.of(), CREATE_ATTRIBUTE);

		// assert

		assertThat(result).isEqualTo(Map.of("kept", "<value>"));
	}

	@Test
	public void shouldReturnNothingWhenNothingIsConfigured() {

		// act

		var result = AwsUtils.createStaticAttributes(configure(Map.of()), Set.of(), CREATE_ATTRIBUTE);

		// assert

		assertThat(result).isEmpty();
	}

	@Test
	public void shouldNotChangeHostileText() {

		// arrange

		var text = "\"quoted\" 'text' <b>\r\nsecond line; a,b,c \\ \u20AC \uD83D\uDE00 ${realmLowerCase}";

		// act

		var result = AwsUtils.createStaticAttributes(configure(Map.of("attribute", text)), Map.of("header", text).entrySet(), CREATE_ATTRIBUTE);

		// assert

		assertThat(result).isEqualTo(Map.of("attribute", "<" + text + ">", "header", "<" + text + ">"));
	}

	@Test
	public void shouldThrowWhenTheConfigurationIsNull() {

		// act

		var thrown = catchThrowable(() -> AwsUtils.createStaticAttributes(null, Set.of(), CREATE_ATTRIBUTE));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("attributesConfiguration is required");
	}

	@Test
	public void shouldThrowWhenTheCustomHeadersAreNull() {

		// act

		var thrown = catchThrowable(() -> AwsUtils.createStaticAttributes(configure(Map.of()), null, CREATE_ATTRIBUTE));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("customHeaders is required");
	}

	@Test
	public void shouldPassOnTheExceptionOfTheFactory() {

		// arrange

		var failure = new IllegalArgumentException("attribute refused");

		// act

		var thrown = catchThrowable(() -> AwsUtils.createStaticAttributes(configure(Map.of("environment", "production")), Set.of(), value -> {
			throw failure;
		}));

		// assert

		assertThat(thrown).isSameAs(failure);
	}
}
