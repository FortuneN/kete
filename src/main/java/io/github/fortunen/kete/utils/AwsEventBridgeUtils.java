package io.github.fortunen.kete.utils;

import java.io.IOException;

import lombok.SneakyThrows;
import software.amazon.awssdk.services.eventbridge.model.PutEventsResponse;

public final class AwsEventBridgeUtils {

	private AwsEventBridgeUtils() {}

	// EventBridge reports per-entry failures (throttling, internal errors) inside an HTTP 200 response

	@SneakyThrows
	public static void requireAccepted(PutEventsResponse response) {

		ValidationUtils.requireNonNull(response, "response is required");

		var failedEntryCount = response.failedEntryCount();

		if (ValidationUtils.isNotNull(failedEntryCount) && failedEntryCount > 0) {

			var failedEntry = response.entries().stream().filter(entry -> ValidationUtils.isNotNull(entry.errorCode())).findFirst().orElse(null);
			var reason = ValidationUtils.isNotNull(failedEntry) ? failedEntry.errorCode() + " : " + failedEntry.errorMessage() : failedEntryCount + " failed entries";

			throw new IOException("EventBridge rejected the event : " + reason);
		}
	}
}
