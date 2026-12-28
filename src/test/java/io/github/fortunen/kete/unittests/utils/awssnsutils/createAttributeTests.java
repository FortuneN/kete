package io.github.fortunen.kete.unittests.utils.awssnsutils;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.AwsSnsUtils;
import software.amazon.awssdk.services.sns.model.MessageAttributeValue;

public class createAttributeTests {

	@Test
	public void shouldCreateAnAttributeOfTheTypeString() {

		// act

		var result = AwsSnsUtils.createAttribute("LOGIN");

		// assert

		assertThat(result).isEqualTo(MessageAttributeValue.builder().dataType("String").stringValue("LOGIN").build());
		assertThat(result.dataType()).isEqualTo("String");
		assertThat(result.stringValue()).isEqualTo("LOGIN");
		assertThat(result.binaryValue()).isNull();
	}

	@Test
	public void shouldNotChangeHostileText() {

		// arrange

		var text = " \"quoted\" 'text' <b>\r\nsecond line \\ \u20AC \uD83D\uDE00 ${realmLowerCase} ";

		// act

		var result = AwsSnsUtils.createAttribute(text);

		// assert

		assertThat(result.stringValue()).isEqualTo(text);
	}

	@Test
	public void shouldCreateAnAttributeWithoutAValueForNull() {

		// act

		var result = AwsSnsUtils.createAttribute(null);

		// assert

		assertThat(result.dataType()).isEqualTo("String");
		assertThat(result.stringValue()).isNull();
	}
}
