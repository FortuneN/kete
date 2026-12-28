package io.github.fortunen.kete.utils;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.Map;
import java.util.Set;

import com.azure.messaging.servicebus.ServiceBusClientBuilder;
import com.azure.messaging.servicebus.ServiceBusMessage;
import com.azure.messaging.servicebus.ServiceBusSenderClient;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import lombok.SneakyThrows;

public final class AzureServiceBusUtils {

	private AzureServiceBusUtils() {}

	public static final int DEFAULT_TLS_PORT = 5671;
	public static final int DEFAULT_CUSTOM_ENDPOINT_PORT = 5672;

	public record ServiceEndpoint(String host, int port) {}

	// a custom endpoint wins over the connection string, which wins over the namespace

	public static ServiceEndpoint getServiceEndpoint(String customEndpointAddress, String connectionString, String fullyQualifiedNamespace) {

		if (ValidationUtils.isNotBlank(customEndpointAddress)) {
			return parseServiceEndpoint(customEndpointAddress, DEFAULT_CUSTOM_ENDPOINT_PORT);
		}

		if (ValidationUtils.isNotBlank(connectionString)) {

			var endpoint = AzureUtils.getConnectionStringValue(connectionString, "Endpoint").orElseThrow(() -> new IllegalStateException("connection-string must contain an Endpoint"));

			return parseServiceEndpoint(endpoint, isEmulator(connectionString) ? DEFAULT_CUSTOM_ENDPOINT_PORT : DEFAULT_TLS_PORT);
		}

		return new ServiceEndpoint(fullyQualifiedNamespace, DEFAULT_TLS_PORT);
	}

	// Service Bus speaks AMQP, so opening a TCP connection is the cheapest proof that it can be reached

	@SneakyThrows
	public static void verifyConnection(String host, int port, int timeoutMillis) {
		try (var socket = new Socket()) {
			socket.connect(new InetSocketAddress(host, port), timeoutMillis);
		}
	}

	public static ServiceBusSenderClient createSender(ServiceBusClientBuilder clientBuilder, String name, boolean isQueue) {

		ValidationUtils.requireNonNull(clientBuilder, "clientBuilder is required");

		var senderBuilder = clientBuilder.sender();

		return isQueue ? senderBuilder.queueName(name).buildClient() : senderBuilder.topicName(name).buildClient();
	}

	// the subject and the session id are optional (null)

	public static ServiceBusMessage createMessage(EventMessage message, Set<Map.Entry<String, String>> customHeaders, String subject, String sessionId) {

		ValidationUtils.requireNonNull(message, "message is required");
		ValidationUtils.requireNonNull(customHeaders, "customHeaders is required");

		var serviceBusMessage = new ServiceBusMessage(message.eventBody());
		var properties = serviceBusMessage.getApplicationProperties();

		serviceBusMessage.setContentType(message.contentType());

		properties.put(Constants.MESSAGE_HEADER_EVENT_KIND, message.kind());
		properties.put(Constants.MESSAGE_HEADER_EVENT_TYPE, message.eventType());
		properties.put(Constants.MESSAGE_HEADER_CONTENT_TYPE, message.contentType());

		for (var entry : customHeaders) {
			properties.put(entry.getKey(), entry.getValue());
		}

		if (ValidationUtils.isNotNull(subject)) {
			serviceBusMessage.setSubject(subject);
		}

		if (ValidationUtils.isNotNull(sessionId)) {
			serviceBusMessage.setSessionId(sessionId);
		}

		return serviceBusMessage;
	}

	// the emulator speaks AMQP without TLS

	private static boolean isEmulator(String connectionString) {
		return Boolean.parseBoolean(AzureUtils.getConnectionStringValue(connectionString, "UseDevelopmentEmulator").orElse("").trim());
	}

	private static ServiceEndpoint parseServiceEndpoint(String endpoint, int defaultPort) {

		var uri = AzureUtils.parseEndpoint(endpoint.trim());

		ValidationUtils.requireNonBlank(uri.getHost(), "'" + endpoint + "' must have a host name of letters, digits, '-' and '.' (an underscore is not allowed)");

		return new ServiceEndpoint(uri.getHost(), uri.getPort() != -1 ? uri.getPort() : defaultPort);
	}
}
