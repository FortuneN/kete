package io.github.fortunen.kete.utils;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

import org.apache.pulsar.client.api.Authentication;
import org.apache.pulsar.client.api.AuthenticationFactory;
import org.apache.pulsar.client.api.ClientBuilder;
import org.apache.pulsar.client.api.CompressionType;
import org.apache.pulsar.client.api.Producer;
import org.apache.pulsar.client.api.ProducerBuilder;
import org.apache.pulsar.client.api.PulsarClient;
import org.apache.pulsar.client.api.PulsarClientException.AuthorizationException;
import org.apache.pulsar.client.api.PulsarClientException.NotFoundException;
import org.apache.pulsar.client.api.PulsarClientException.ProducerBusyException;
import org.apache.pulsar.client.api.PulsarClientException.TopicDoesNotExistException;
import org.apache.pulsar.client.api.TypedMessageBuilder;
import org.apache.pulsar.client.impl.auth.AuthenticationBasic;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.OAuthMaterial;
import io.github.fortunen.kete.TlsMaterial;
import lombok.SneakyThrows;

public final class PulsarUtils {

	private PulsarUtils() {}

	// null means not configured: the Pulsar client then keeps its own value

	public record ClientSettings(String serviceUrl, String listenerName, Integer operationTimeoutSeconds, Integer connectionTimeoutSeconds, Integer keepAliveIntervalSeconds, Authentication authentication) {}

	public record ProducerSettings(String producerName, CompressionType compressionType, boolean batchingEnabled, long batchingMaxPublishDelay, TimeUnit batchingMaxPublishDelayUnit, Integer batchingMaxMessages,
		boolean blockIfQueueFull, int maxPendingMessages, Integer sendTimeoutSeconds) {}

	// null when no authentication is configured

	public static Authentication createAuthentication(OAuthMaterial oauth, String token, String username, String password) {

		if (ValidationUtils.isNotNull(oauth)) {
			return AuthenticationFactory.token(() -> oauth.getAccessToken().getValue());
		}

		if (ValidationUtils.isNotBlank(token)) {
			return AuthenticationFactory.token(token);
		}

		if (ValidationUtils.isNotBlank(username)) {

			var authentication = new AuthenticationBasic();

			authentication.configure(createBasicAuthenticationParameters(username, password));

			return authentication;
		}

		return null;
	}

	@SneakyThrows
	public static ClientBuilder createClientBuilder(ClientSettings settings, TlsMaterial tls) {

		ValidationUtils.requireNonNull(settings, "settings is required");
		ValidationUtils.requireNonNull(tls, "tls is required");

		var clientBuilder = PulsarClient.builder().serviceUrl(settings.serviceUrl());

		if (ValidationUtils.isNotNull(settings.operationTimeoutSeconds())) {
			clientBuilder.operationTimeout(settings.operationTimeoutSeconds(), TimeUnit.SECONDS);
		}

		if (ValidationUtils.isNotNull(settings.connectionTimeoutSeconds())) {
			clientBuilder.connectionTimeout(TimeUtils.toMillis(settings.connectionTimeoutSeconds()), TimeUnit.MILLISECONDS);
		}

		if (ValidationUtils.isNotNull(settings.keepAliveIntervalSeconds())) {
			clientBuilder.keepAliveInterval(settings.keepAliveIntervalSeconds(), TimeUnit.SECONDS);
		}

		// for multi-listener clusters

		if (ValidationUtils.isNotBlank(settings.listenerName())) {
			clientBuilder.listenerName(settings.listenerName());
		}

		if (ValidationUtils.isNotNull(settings.authentication())) {
			clientBuilder.authentication(settings.authentication());
		}

		if (tls.isEnabled()) {

			clientBuilder.enableTlsHostnameVerification(tls.isVerifyHostname());

			// JKS-based TLS is required even for just truststore-only TLS

			clientBuilder.useKeyStoreTls(true);

			clientBuilder.tlsTrustStoreType(tls.getTrustStoreType());
			clientBuilder.tlsTrustStorePath(tls.getTrustStoreFilePath());
			clientBuilder.tlsTrustStorePassword(tls.getTrustStorePassword());

			// key store (only for mTLS - when key-store was explicitly configured)

			if (tls.isKeyStoreConfigured()) {
				clientBuilder.tlsKeyStoreType(tls.getKeyStoreType());
				clientBuilder.tlsKeyStorePath(tls.getKeyStoreFilePath());
				clientBuilder.tlsKeyStorePassword(tls.getKeyStorePassword());
			}
		}

		return clientBuilder;
	}

	// a templated topic is only known per event: ask about a stand-in name, any answer about it proves the connection

	@SneakyThrows
	public static void verifyConnection(PulsarClient client, String topic, boolean isTopicTemplated, int timeoutSeconds) {

		ValidationUtils.requireNonNull(client, "client is required");

		var verifiedTopic = isTopicTemplated ? TemplateUtils.replacePlaceholders(topic, Constants.ID) : topic;

		try {
			client.getPartitionsForTopic(verifiedTopic, true).get(timeoutSeconds, TimeUnit.SECONDS);
		} catch (ExecutionException exception) {
			if (!isTopicTemplated || !isAnswerAboutTopic(exception.getCause())) {
				throw exception;
			}
		}
	}

	// Pulsar accepts a name once per topic: when another connection of this route, or another Keycloak node, holds it, add a unique ending

	@SneakyThrows
	public static Producer<byte[]> createProducer(PulsarClient client, String topic, ProducerSettings settings) {

		ValidationUtils.requireNonNull(client, "client is required");
		ValidationUtils.requireNonNull(settings, "settings is required");

		if (ValidationUtils.isNull(settings.producerName())) {
			return createProducerBuilder(client, topic, settings).create();
		}

		try {
			return createProducerBuilder(client, topic, settings).producerName(settings.producerName()).create();
		} catch (ProducerBusyException exception) {
			return createProducerBuilder(client, topic, settings).producerName(settings.producerName() + "-" + UUID.randomUUID()).create();
		}
	}

	public static TypedMessageBuilder<byte[]> createMessage(Producer<byte[]> producer, EventMessage message, Set<Map.Entry<String, String>> customHeaders) {

		ValidationUtils.requireNonNull(producer, "producer is required");
		ValidationUtils.requireNonNull(message, "message is required");
		ValidationUtils.requireNonNull(customHeaders, "customHeaders is required");

		var messageBuilder = producer.newMessage()
			.value(message.eventBody())
			.key(message.eventType());

		for (var entry : customHeaders) {
			messageBuilder.property(entry.getKey(), entry.getValue());
		}

		messageBuilder
			.property(Constants.MESSAGE_HEADER_EVENT_KIND, message.kind())
			.property(Constants.MESSAGE_HEADER_EVENT_TYPE, message.eventType())
			.property(Constants.MESSAGE_HEADER_CONTENT_TYPE, message.contentType());

		return messageBuilder;
	}

	public static String createBasicAuthenticationParameters(String username, String password) {

		ValidationUtils.requireNonNull(username, "username is required");
		ValidationUtils.requireNonNull(password, "password is required");

		return "{\"userId\":" + toJsonText(username) + ",\"password\":" + toJsonText(password) + "}";
	}

	// credentials that were escaped by hand to fit into the JSON text have to keep working, so only the ones that do not fit are escaped here

	private static String toJsonText(String value) {

		var asConfigured = "\"" + value + "\"";

		return isJsonText(asConfigured) ? asConfigured : JsonUtils.toJson(value);
	}

	private static boolean isJsonText(String json) {

		try {
			var array = JsonUtils.parseJson("[" + json + "]");
			return array.size() == 1 && array.get(0).isTextual();
		} catch (Exception exception) {
			return false;
		}
	}

	private static ProducerBuilder<byte[]> createProducerBuilder(PulsarClient client, String topic, ProducerSettings settings) {

		var producerBuilder = client.newProducer()
			.topic(topic)
			.compressionType(settings.compressionType())
			.enableBatching(settings.batchingEnabled())
			.blockIfQueueFull(settings.blockIfQueueFull())
			.maxPendingMessages(settings.maxPendingMessages())
			.batchingMaxPublishDelay(settings.batchingMaxPublishDelay(), settings.batchingMaxPublishDelayUnit());

		if (ValidationUtils.isNotNull(settings.sendTimeoutSeconds())) {
			producerBuilder.sendTimeout(settings.sendTimeoutSeconds(), TimeUnit.SECONDS);
		}

		if (ValidationUtils.isNotNull(settings.batchingMaxMessages())) {
			producerBuilder.batchingMaxMessages(settings.batchingMaxMessages());
		}

		return producerBuilder;
	}

	private static boolean isAnswerAboutTopic(Throwable cause) {
		return cause instanceof TopicDoesNotExistException || cause instanceof NotFoundException || cause instanceof AuthorizationException;
	}
}
