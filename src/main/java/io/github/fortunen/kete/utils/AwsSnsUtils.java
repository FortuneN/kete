package io.github.fortunen.kete.utils;

import software.amazon.awssdk.services.sns.model.MessageAttributeValue;

public final class AwsSnsUtils {

	private AwsSnsUtils() {}

	public static MessageAttributeValue createAttribute(String value) {
		return MessageAttributeValue.builder().dataType("String").stringValue(value).build();
	}
}
