package io.github.fortunen.kete.utils;

import java.util.Map;
import java.util.Set;

import com.azure.messaging.eventhubs.EventData;
import com.azure.messaging.eventhubs.EventHubClientBuilder;
import com.azure.messaging.eventhubs.models.SendOptions;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;

public final class AzureEventHubsUtils {

	private AzureEventHubsUtils() {}

	// the event hub is optional (blank): it can be part of the connection string

	public static void useConnectionString(EventHubClientBuilder clientBuilder, String connectionString, String eventHub) {

		ValidationUtils.requireNonNull(clientBuilder, "clientBuilder is required");

		if (ValidationUtils.isNotBlank(eventHub)) {
			clientBuilder.connectionString(connectionString, eventHub);
		} else {
			clientBuilder.connectionString(connectionString);
		}
	}

	public static EventData createEventData(EventMessage message, Set<Map.Entry<String, String>> customHeaders) {

		ValidationUtils.requireNonNull(message, "message is required");
		ValidationUtils.requireNonNull(customHeaders, "customHeaders is required");

		var eventData = new EventData(message.eventBody());
		var properties = eventData.getProperties();

		properties.put(Constants.MESSAGE_HEADER_EVENT_KIND, message.kind());
		properties.put(Constants.MESSAGE_HEADER_EVENT_TYPE, message.eventType());
		properties.put(Constants.MESSAGE_HEADER_CONTENT_TYPE, message.contentType());

		for (var entry : customHeaders) {
			properties.put(entry.getKey(), entry.getValue());
		}

		return eventData;
	}

	// both are optional (null): Event Hubs then picks the partition

	public static SendOptions createSendOptions(String partitionKey, String partitionId) {

		var sendOptions = new SendOptions();

		if (ValidationUtils.isNotNull(partitionKey)) {
			sendOptions.setPartitionKey(partitionKey);
		}

		if (ValidationUtils.isNotNull(partitionId)) {
			sendOptions.setPartitionId(partitionId);
		}

		return sendOptions;
	}
}
