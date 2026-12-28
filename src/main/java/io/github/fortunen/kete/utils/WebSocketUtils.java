package io.github.fortunen.kete.utils;

import java.net.URI;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import javax.net.SocketFactory;

import org.apache.commons.configuration2.MapConfiguration;
import org.java_websocket.client.WebSocketClient;
import org.java_websocket.drafts.Draft_6455;
import org.java_websocket.handshake.ServerHandshake;
import org.java_websocket.protocols.IProtocol;
import org.java_websocket.protocols.Protocol;
import org.slf4j.Logger;

import io.github.fortunen.kete.DestinationConfig;
import io.github.fortunen.kete.OAuthMaterial;
import io.github.fortunen.kete.TlsMaterial;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public final class WebSocketUtils {

	private WebSocketUtils() {}

	public static final String URL = "url";
	public static final String HOST = "host";
	public static final String PORT = "port";
	public static final String PATH = "path";
	public static final int DEFAULT_WS_PORT = 80;
	public static final int DEFAULT_WSS_PORT = 443;

	// the path is only known (not null) when the endpoint is configured with host, port and path

	public record Endpoint(String url, String scheme, String host, int port, String path, TlsMaterial tls) {}

	// null means not configured: Java-WebSocket then keeps its own value

	public record Settings(Draft_6455 draft, SocketFactory socketFactory, int connectionTimeoutSeconds, TimeUnit connectionTimeoutUnit, Integer connectionLostTimeoutSeconds) {}

	// `url` wins over host/port/path; a wss url turns TLS on by rebuilding the TLS material

	public static Endpoint resolveEndpoint(MapConfiguration configuration, TlsMaterial tls) {

		ValidationUtils.requireNonNull(configuration, "configuration is required");
		ValidationUtils.requireNonNull(tls, "tls is required");

		var url = configuration.getString(URL, "").trim();

		if (ValidationUtils.isNotBlank(url)) {
			return resolveUrl(url, configuration, tls);
		}

		var host = ValidationUtils.requireNonBlank(configuration.getString(HOST, "").trim(), HOST + " is required");
		var scheme = tls.isEnabled() ? "wss" : "ws";
		var port = ValidationUtils.requireValidPort(configuration.getInt(PORT, tls.isEnabled() ? DEFAULT_WSS_PORT : DEFAULT_WS_PORT), PORT);

		var path = configuration.getString(PATH, "/").trim();

		if (!path.startsWith("/")) {
			path = "/" + path;
		}

		return new Endpoint(scheme + "://" + host + ":" + port + path, scheme, host, port, path, tls);
	}

	// null when no subprotocol is configured

	public static Draft_6455 createDraft(String subprotocols) {

		if (ValidationUtils.isBlank(subprotocols)) {
			return null;
		}

		List<IProtocol> protocols = Arrays.stream(subprotocols.split(","))
			.map(String::trim)
			.filter(ValidationUtils::isNotBlank)
			.map(Protocol::new)
			.collect(Collectors.toList());

		return protocols.isEmpty() ? null : new Draft_6455(Collections.emptyList(), protocols);
	}

	// null when TLS is off

	public static SocketFactory createSocketFactory(TlsMaterial tls) {

		ValidationUtils.requireNonNull(tls, "tls is required");

		if (!tls.isEnabled()) {
			return null;
		}

		return tls.isVerifyHostname() ? tls.getHostnameVerifyingSocketFactory() : tls.getKeyStoreAndTrustStoreSSLContext().getSocketFactory();
	}

	// oauth is null when it is off

	public static Map<String, String> createHandshakeHeaders(Map<String, String> customHeaders, OAuthMaterial oauth) {

		ValidationUtils.requireNonNull(customHeaders, "customHeaders is required");

		if (ValidationUtils.isNull(oauth)) {
			return new HashMap<>(customHeaders);
		}

		var handshakeHeaders = HeaderUtils.withoutHeader(customHeaders, HeaderUtils.AUTHORIZATION);

		handshakeHeaders.put(HeaderUtils.AUTHORIZATION, oauth.getAccessToken().toAuthorizationHeader());

		return handshakeHeaders;
	}

	@SneakyThrows
	public static WebSocketClient connect(String url, Map<String, String> handshakeHeaders, Settings settings, Logger log) {

		ValidationUtils.requireNonNull(settings, "settings is required");
		ValidationUtils.requireNonNull(log, "log is required");

		var client = ValidationUtils.isNotNull(settings.draft())
			? new LoggingWebSocketClient(URI.create(url), settings.draft(), handshakeHeaders, TimeUtils.toMillis(settings.connectionTimeoutSeconds()), log)
			: new LoggingWebSocketClient(URI.create(url), handshakeHeaders, log);

		if (ValidationUtils.isNotNull(settings.socketFactory())) {
			client.setSocketFactory(settings.socketFactory());
		}

		if (ValidationUtils.isNotNull(settings.connectionLostTimeoutSeconds())) {
			client.setConnectionLostTimeout(settings.connectionLostTimeoutSeconds());
		}

		ValidationUtils.requireTrue(client.connectBlocking(settings.connectionTimeoutSeconds(), settings.connectionTimeoutUnit()), () -> new RuntimeException("failed to connect to WebSocket server at " + url));

		return client;
	}

	private static Endpoint resolveUrl(String url, MapConfiguration configuration, TlsMaterial tls) {

		var parsedUri = URI.create(TemplateUtils.maskTemplates(url));
		var host = ValidationUtils.requireNonBlank(parsedUri.getHost(), "url must contain a valid host");

		HeaderUtils.warnAboutCredentialsInUrl(parsedUri, DestinationConfig.HEADERS + "." + HeaderUtils.AUTHORIZATION, log);

		if (url.startsWith("wss://")) {
			return new Endpoint(url, "wss", host, parsedUri.getPort() > 0 ? parsedUri.getPort() : DEFAULT_WSS_PORT, null, tls.isEnabled() ? tls : enableTls(configuration));
		}

		ValidationUtils.requireTrue(url.startsWith("ws://"), "url must start with 'ws://' or 'wss://'");

		return new Endpoint(url, "ws", host, parsedUri.getPort() > 0 ? parsedUri.getPort() : DEFAULT_WS_PORT, null, tls);
	}

	private static TlsMaterial enableTls(MapConfiguration configuration) {

		var tlsConfig = ConfigurationUtils.getSubSet(configuration, DestinationConfig.TLS);

		tlsConfig.getMap().put("enabled", "true");

		return TlsMaterial.builder().withConfiguration(tlsConfig).build();
	}

	private static final class LoggingWebSocketClient extends WebSocketClient {

		private final Logger log;

		private LoggingWebSocketClient(URI serverUri, Map<String, String> handshakeHeaders, Logger log) {
			super(serverUri, handshakeHeaders);
			this.log = log;
		}

		private LoggingWebSocketClient(URI serverUri, Draft_6455 draft, Map<String, String> handshakeHeaders, int connectTimeoutMillis, Logger log) {
			super(serverUri, draft, handshakeHeaders, connectTimeoutMillis);
			this.log = log;
		}

		@Override
		public void onOpen(ServerHandshake handshake) {}

		@Override
		public void onMessage(String message) {}

		@Override
		public void onClose(int code, String reason, boolean remote) {
			log.debug("WebSocket closed: code={}, reason={}, remote={}", code, reason, remote);
		}

		@Override
		public void onError(Exception exception) {
			log.warn("WebSocket error", exception);
		}
	}
}
