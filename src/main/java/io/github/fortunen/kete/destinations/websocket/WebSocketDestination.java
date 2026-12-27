package io.github.fortunen.kete.destinations.websocket;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.java_websocket.client.WebSocketClient;

import io.github.fortunen.kete.Component;
import io.github.fortunen.kete.Destination;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.OAuthMaterial;
import io.github.fortunen.kete.utils.TemplateUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import io.github.fortunen.kete.utils.WebSocketUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;

@Data
@Slf4j
@Component(name = "websocket")
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
public class WebSocketDestination extends Destination<WebSocketDestinationConfig> {

	private String url;
	private OAuthMaterial oauth;
	private boolean isBinaryMode;
	private boolean isUrlTemplated;
	private boolean isOauthEnabled;
	private WebSocketClient webSocketClient;
	private Map<String, String> customHeaders;
	private WebSocketUtils.Settings connectionSettings;
	private ConcurrentHashMap<String, WebSocketClient> clientCache = new ConcurrentHashMap<>();

	@Override
	@SneakyThrows
	public void doInitialize() {

		ValidationUtils.requireNonNull(config, "config is required");

		url = config.getUrl();
		oauth = config.getOauth();
		isBinaryMode = config.isBinaryMode();
		isOauthEnabled = config.isOauthEnabled();
		customHeaders = config.getCustomHeaders();
		isUrlTemplated = config.isUrlTemplated();
		connectionSettings = new WebSocketUtils.Settings(config.getDraft(), config.getSocketFactory(), config.getConnectionTimeoutSeconds(), config.getConnectionTimeoutUnit(), config.isHasConnectionLostTimeout() ? config.getConnectionLostTimeoutSeconds() : null);

		// verify connection (templated URLs are only known per event; their clients connect on first use)

		if (!isUrlTemplated) {
			webSocketClient = connect(url);
		}
	}

	@Override
	public boolean isHealthy() {

		// templated mode creates per-url clients on demand in doSend

		if (isUrlTemplated) {
			return true;
		}

		return ValidationUtils.isNotNull(webSocketClient) && webSocketClient.isOpen();
	}

	@Override
	@SneakyThrows
	public void doSend(EventMessage message) {

		ValidationUtils.requireNonNull(message, "message is required");

		var actualUrl = isUrlTemplated ? TemplateUtils.substitute(url, message) : url;
		var client = isUrlTemplated ? clientCache.computeIfAbsent(actualUrl, this::connect) : webSocketClient;

		if (isBinaryMode) {
			client.send(message.eventBody());
		} else {
			client.send(new String(message.eventBody(), StandardCharsets.UTF_8));
		}
	}

	private WebSocketClient connect(String targetUrl) {
		return WebSocketUtils.connect(targetUrl, WebSocketUtils.createHandshakeHeaders(customHeaders, isOauthEnabled ? oauth : null), connectionSettings, log);
	}

	@Override
	public void close() {
		ValidationUtils.tryClose(webSocketClient, "webSocketClient");
		clientCache.forEach((url, client) -> ValidationUtils.tryClose(client, "client for " + url));
		clientCache.clear();
	}
}
