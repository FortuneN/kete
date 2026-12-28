package io.github.fortunen.kete.utils;

import java.time.Duration;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.NatsAuthMaterial;
import io.github.fortunen.kete.TlsMaterial;
import io.nats.client.Connection;
import io.nats.client.JetStream;
import io.nats.client.JetStreamApiException;
import io.nats.client.JetStreamOptions;
import io.nats.client.Options;
import io.nats.client.impl.Headers;
import io.nats.client.impl.NatsMessage;
import lombok.SneakyThrows;

public final class NatsUtils {

	private NatsUtils() {}

	private static final int STREAM_NOT_FOUND = 10059;

	public static String[] parseServers(String servers) {

		ValidationUtils.requireNonBlank(servers, "servers is required");

		var serverUrls = Arrays.stream(servers.split(",")).map(String::trim).filter(ValidationUtils::isNotBlank).toArray(String[]::new);

		// without any, the client would connect to localhost

		ValidationUtils.requireTrue(ValidationUtils.isNotNullOrEmpty(serverUrls), "servers is required");

		return serverUrls;
	}

	// reconnectBufferSize(0): publishes during a reconnect fail fast instead of silently
	// buffering into the client (route retry and pool replacement handle the failure)

	public static Options.Builder createOptionsBuilder(String[] servers, int connectionTimeoutSeconds, int pingIntervalSeconds, String connectionName, TlsMaterial tls) {

		ValidationUtils.requireNonNull(servers, "servers is required");
		ValidationUtils.requireNonNegative(connectionTimeoutSeconds, "connectionTimeoutSeconds must be non-negative");
		ValidationUtils.requireNonNegative(pingIntervalSeconds, "pingIntervalSeconds must be non-negative");
		ValidationUtils.requireNonBlank(connectionName, "connectionName is required");
		ValidationUtils.requireNonNull(tls, "tls is required");

		var builder = new Options.Builder()
			.servers(servers)
			.connectionTimeout(Duration.ofMillis(TimeUtils.toMillis(connectionTimeoutSeconds)))
			.pingInterval(Duration.ofSeconds(pingIntervalSeconds))
			.connectionName(connectionName)
			.maxReconnects(-1)
			.reconnectBufferSize(0)
			.tlsVerifyHostname(tls.isVerifyHostname()); // on by default since jnats 2.27, also for tls:// servers without tls.enabled

		if (tls.isEnabled()) {
			builder.sslContext(tls.isVerifyHostname() ? tls.getHostnameVerifyingSSLContext() : tls.getKeyStoreAndTrustStoreSSLContext());
		}

		return builder;
	}

	public static Options createOptions(String[] servers, int connectionTimeoutSeconds, int pingIntervalSeconds, String connectionName, NatsAuthMaterial authMaterial, TlsMaterial tls) {

		ValidationUtils.requireNonNull(authMaterial, "authMaterial is required");

		var builder = createOptionsBuilder(servers, connectionTimeoutSeconds, pingIntervalSeconds, connectionName, tls);

		authMaterial.applyTo(builder);

		return builder.build();
	}

	public static boolean isConnected(Connection connection) {

		ValidationUtils.requireNonNull(connection, "connection is required");

		return connection.getStatus() == Connection.Status.CONNECTED;
	}

	@SneakyThrows
	public static void requireStream(Connection connection, String stream) {

		ValidationUtils.requireNonNull(connection, "connection is required");

		var missing = "stream '" + stream + "' does not exist on the NATS server";

		try {
			ValidationUtils.requireNonNull(connection.jetStreamManagement().getStreamInfo(stream), missing);
		} catch (JetStreamApiException exception) {
			ValidationUtils.requireFalse(exception.getApiErrorCode() == STREAM_NOT_FOUND, () -> new IllegalStateException(missing, exception));
			throw exception;
		}
	}

	@SneakyThrows
	public static JetStream createJetStream(Connection connection, Duration publishTimeout) {

		ValidationUtils.requireNonNull(connection, "connection is required");

		return connection.jetStream(JetStreamOptions.builder().publishNoAck(false).requestTimeout(publishTimeout).build());
	}

	// NATS allows only ASCII, and no spaces in a name

	public static Headers createStaticHeaders(Set<Map.Entry<String, String>> customHeaders) {

		ValidationUtils.requireNonNull(customHeaders, "customHeaders is required");

		var headers = new Headers();

		for (var entry : customHeaders) {
			try {
				headers.add(entry.getKey(), entry.getValue());
			} catch (IllegalArgumentException exception) {
				throw new IllegalStateException("the header '" + entry.getKey() + "' cannot be sent: " + exception.getMessage(), exception);
			}
		}

		return headers;
	}

	// message headers take priority over custom headers

	public static Headers createHeaders(EventMessage message, Headers staticHeaders) {

		ValidationUtils.requireNonNull(message, "message is required");
		ValidationUtils.requireNonNull(staticHeaders, "staticHeaders is required");

		var headers = new Headers(staticHeaders);

		headers.put(Constants.MESSAGE_HEADER_EVENT_KIND, message.kind());
		headers.put(Constants.MESSAGE_HEADER_EVENT_TYPE, message.eventType());
		headers.put(Constants.MESSAGE_HEADER_CONTENT_TYPE, message.contentType());

		return headers;
	}

	// blocks until the server acknowledges the message or the publish timeout ends

	@SneakyThrows
	public static void publish(JetStream jetStream, String subject, Headers headers, byte[] body) {

		ValidationUtils.requireNonNull(jetStream, "jetStream is required");

		jetStream.publish(NatsMessage.builder().subject(subject).data(body).headers(headers).build());
	}
}
