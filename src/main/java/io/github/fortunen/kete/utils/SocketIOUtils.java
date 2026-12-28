package io.github.fortunen.kete.utils;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.apache.commons.lang3.StringUtils;
import org.json.JSONObject;

import io.github.fortunen.kete.OAuthMaterial;
import io.github.fortunen.kete.TlsMaterial;
import io.socket.client.IO;
import io.socket.client.Socket;
import lombok.SneakyThrows;
import okhttp3.Headers;
import okhttp3.OkHttpClient;

public final class SocketIOUtils {

	private SocketIOUtils() {}

	// without WebSocket the server answers a request only when it has something to say, at the latest with its ping after 25 seconds; this is also what the client uses without TLS

	public static final int MIN_READ_TIMEOUT_SECONDS = 60;

	// Socket.IO takes the namespace from the path, which ends where the query starts

	public static String createSocketUrl(String url, String namespace) {

		if (ValidationUtils.isBlank(namespace)) {
			return url;
		}

		ValidationUtils.requireNonNull(url, "url is required");

		var queryStart = url.contains("?") ? url.indexOf('?') : url.length();

		return StringUtils.stripEnd(url.substring(0, queryStart), "/") + (namespace.startsWith("/") ? namespace : "/" + namespace) + url.substring(queryStart);
	}

	// the path is optional (null): Socket.IO then uses its own

	public static IO.Options createOptions(String path, int timeoutSeconds, Map<String, String> customHeaders, TlsMaterial tls) {

		ValidationUtils.requireNonNull(customHeaders, "customHeaders is required");
		ValidationUtils.requireNonNull(tls, "tls is required");

		var options = new IO.Options();

		options.reconnection = true;
		options.forceNew = true; // otherwise routes to one server with different namespaces share a connection, with the headers, token, path and tls of the route that connects first
		options.timeout = timeoutSeconds * 1000L;

		if (ValidationUtils.isNotNull(path)) {
			options.path = path;
		}

		if (!customHeaders.isEmpty()) {

			var extraHeaders = new HashMap<String, List<String>>();

			// the client refuses a wrong header only while it connects, where the reason gets lost

			Headers.of(customHeaders);

			for (var entry : customHeaders.entrySet()) {
				extraHeaders.put(entry.getKey(), Collections.singletonList(entry.getValue()));
			}

			options.extraHeaders = extraHeaders;
		}

		if (tls.isEnabled()) {

			var clientBuilder = new OkHttpClient.Builder().readTimeout(TimeUtils.toMillis(Math.max(timeoutSeconds, MIN_READ_TIMEOUT_SECONDS)), TimeUnit.MILLISECONDS);

			OkHttpUtils.applyTls(clientBuilder, tls.getKeyStoreAndTrustStoreSSLContext(), tls);

			var client = clientBuilder.build();

			options.callFactory = client;
			options.webSocketFactory = client;
		}

		return options;
	}

	// the token is short-lived, so it is only added right before a socket is created

	public static void addAuthorization(IO.Options options, OAuthMaterial oauth) {

		ValidationUtils.requireNonNull(options, "options is required");
		ValidationUtils.requireNonNull(oauth, "oauth is required");

		if (ValidationUtils.isNull(options.extraHeaders)) {
			options.extraHeaders = new HashMap<>();
		}

		options.extraHeaders.keySet().removeIf(HeaderUtils.AUTHORIZATION::equalsIgnoreCase);
		options.extraHeaders.put(HeaderUtils.AUTHORIZATION, Collections.singletonList(oauth.getAccessToken().toAuthorizationHeader()));
	}

	@SneakyThrows
	public static void connect(Socket socket, int timeoutSeconds) {

		ValidationUtils.requireNonNull(socket, "socket is required");

		var latch = new CountDownLatch(1);

		socket.on(Socket.EVENT_CONNECT, args -> latch.countDown());
		socket.connect();

		ValidationUtils.requireTrue(latch.await(timeoutSeconds, TimeUnit.SECONDS), "failed to connect to Socket.IO server within " + timeoutSeconds + " seconds");
	}

	// emit() on a disconnected socket buffers silently instead of throwing; fail fast so
	// route retry and pool replacement handle the outage

	@SneakyThrows
	public static void send(Socket socket, String eventName, String contentType, String body) {

		ValidationUtils.requireNonNull(socket, "socket is required");
		ValidationUtils.requireNonNull(contentType, "contentType is required");
		ValidationUtils.requireTrue(socket.connected(), "socket is not connected");

		if (contentType.contains("json")) {
			socket.emit(eventName, new JSONObject(body));
		} else {
			socket.emit(eventName, body);
		}
	}
}
