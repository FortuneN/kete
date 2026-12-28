package io.github.fortunen.kete.utils;

import java.time.Duration;

import com.azure.core.util.Context;
import com.azure.storage.queue.QueueClient;
import com.azure.storage.queue.QueueClientBuilder;

public final class AzureStorageQueueUtils {

	private AzureStorageQueueUtils() {}

	public static String getServiceEndpoint(String connectionString) {

		var queueEndpoint = AzureUtils.getConnectionStringValue(connectionString, "QueueEndpoint");

		if (queueEndpoint.isPresent()) {
			return queueEndpoint.get();
		}

		var protocol = AzureUtils.getConnectionStringValue(connectionString, "DefaultEndpointsProtocol").orElse("https");
		var accountName = AzureUtils.getConnectionStringValue(connectionString, "AccountName").orElseThrow(() -> new IllegalStateException("connection-string must contain AccountName or QueueEndpoint"));
		var endpointSuffix = AzureUtils.getConnectionStringValue(connectionString, "EndpointSuffix").orElse("core.windows.net");

		return protocol + "://" + accountName + ".queue." + endpointSuffix;
	}

	// all pooled destinations of a route share the builder: without the lock, one could build its client for the queue another has just set

	public static QueueClient createClient(QueueClientBuilder clientBuilder, String queue) {

		ValidationUtils.requireNonNull(clientBuilder, "clientBuilder is required");

		synchronized (clientBuilder) {
			return clientBuilder.queueName(queue).buildClient();
		}
	}

	// the time to live is optional (null): Azure then keeps a message for seven days

	public static void send(QueueClient client, String body, Duration timeToLive, Duration timeout) {

		ValidationUtils.requireNonNull(client, "client is required");

		if (ValidationUtils.isNotNull(timeToLive)) {
			client.sendMessageWithResponse(body, null, timeToLive, timeout, Context.NONE);
		} else {
			client.sendMessage(body);
		}
	}
}
