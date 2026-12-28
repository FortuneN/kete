package io.github.fortunen.kete.utils;

import software.amazon.awssdk.services.sqs.model.MessageAttributeValue;

public final class AwsSqsUtils {

	private AwsSqsUtils() {}

	public static MessageAttributeValue createAttribute(String value) {
		return MessageAttributeValue.builder().dataType("String").stringValue(value).build();
	}
}
