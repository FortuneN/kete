package io.github.fortunen.kete.utils;

import java.nio.charset.StandardCharsets;

import com.azure.core.http.rest.RequestOptions;
import com.azure.core.util.BinaryData;
import com.azure.core.util.UrlBuilder;
import com.azure.messaging.webpubsub.WebPubSubServiceClient;
import com.azure.messaging.webpubsub.WebPubSubServiceClientBuilder;
import com.azure.messaging.webpubsub.models.WebPubSubContentType;

public final class AzureWebPubSubUtils {

	private AzureWebPubSubUtils() {}

	public static String getServiceEndpoint(String connectionString) {

		var endpoint = AzureUtils.getConnectionStringValue(connectionString, "Endpoint").orElseThrow(() -> new IllegalStateException("connection-string does not contain an Endpoint"));
		var port = AzureUtils.getConnectionStringValue(connectionString, "Port").orElse("");

		return ValidationUtils.isBlank(port) ? endpoint : UrlBuilder.parse(endpoint).setPort(port.trim()).toString();
	}

	// all pooled destinations of a route share the builder: without the lock, one could build its client for the hub another has just set

	public static WebPubSubServiceClient createClient(WebPubSubServiceClientBuilder clientBuilder, String hub) {

		ValidationUtils.requireNonNull(clientBuilder, "clientBuilder is required");

		synchronized (clientBuilder) {
			return clientBuilder.hub(hub).buildClient();
		}
	}

	// the group is optional (null): the message then goes to everyone

	public static void sendText(WebPubSubServiceClient client, String group, String contentType, byte[] payload) {

		ValidationUtils.requireNonNull(client, "client is required");
		ValidationUtils.requireNonNull(contentType, "contentType is required");
		ValidationUtils.requireNonNull(payload, "payload is required");

		var body = new String(payload, StandardCharsets.UTF_8);
		var webPubSubContentType = contentType.contains("json") ? WebPubSubContentType.APPLICATION_JSON : WebPubSubContentType.TEXT_PLAIN;

		if (ValidationUtils.isNotNull(group)) {
			client.sendToGroup(group, body, webPubSubContentType);
		} else {
			client.sendToAll(body, webPubSubContentType);
		}
	}

	// binary payloads (Avro, Protobuf, CBOR, compressed bodies) go out as binary messages instead of being decoded as text

	public static void sendBinary(WebPubSubServiceClient client, String group, byte[] payload) {

		ValidationUtils.requireNonNull(client, "client is required");
		ValidationUtils.requireNonNull(payload, "payload is required");

		var body = BinaryData.fromBytes(payload);

		if (ValidationUtils.isNotNull(group)) {
			client.sendToGroupWithResponse(group, body, WebPubSubContentType.APPLICATION_OCTET_STREAM, payload.length, new RequestOptions());
		} else {
			client.sendToAllWithResponse(body, WebPubSubContentType.APPLICATION_OCTET_STREAM, payload.length, new RequestOptions());
		}
	}
}
