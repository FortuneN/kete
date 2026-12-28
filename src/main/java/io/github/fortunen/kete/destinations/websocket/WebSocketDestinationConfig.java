package io.github.fortunen.kete.destinations.websocket;

import java.util.concurrent.TimeUnit;

import javax.net.SocketFactory;

import org.java_websocket.drafts.Draft_6455;

import io.github.fortunen.kete.DestinationConfig;
import io.github.fortunen.kete.OAuthMaterial;
import io.github.fortunen.kete.utils.ConfigurationUtils;
import io.github.fortunen.kete.utils.HeaderUtils;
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
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
public class WebSocketDestinationConfig extends DestinationConfig {

	public static final String OAUTH = "oauth";
	public static final String BINARY_MODE = "binary-mode";
	public static final String SUBPROTOCOL = "subprotocol";
	public static final int DEFAULT_CONNECTION_TIMEOUT_SECONDS = 10;
	public static final int DEFAULT_CONNECTION_LOST_TIMEOUT_SECONDS = 60;
	public static final String CONNECTION_TIMEOUT_SECONDS = "connection-timeout-seconds";
	public static final String CONNECTION_LOST_TIMEOUT_SECONDS = "connection-lost-timeout-seconds";

	private int port;
	private String url;
	private String host;
	private String path;
	private String scheme;
	private Draft_6455 draft;
	private boolean binaryMode;
	private OAuthMaterial oauth;
	private boolean oauthEnabled;
	private boolean isUrlTemplated;
	private SocketFactory socketFactory;
	private int connectionTimeoutSeconds;
	private boolean hasConnectionLostTimeout;
	private int connectionLostTimeoutSeconds;
	private TimeUnit connectionTimeoutUnit = TimeUnit.SECONDS;

	@Override
	@SneakyThrows
	protected void doInitialize() {

		ValidationUtils.requireNonNull(configuration, "configuration is required");

		// url wins over host/port/path, and a wss url turns TLS on

		var endpoint = WebSocketUtils.resolveEndpoint(configuration, tls);

		tls = endpoint.tls();
		url = endpoint.url();
		host = endpoint.host();
		port = endpoint.port();
		path = endpoint.path();
		scheme = endpoint.scheme();
		binaryMode = configuration.getBoolean(BINARY_MODE, false);
		connectionTimeoutSeconds = ValidationUtils.requireGreaterThan(configuration.getInt(CONNECTION_TIMEOUT_SECONDS, DEFAULT_CONNECTION_TIMEOUT_SECONDS), 0, CONNECTION_TIMEOUT_SECONDS + " must be greater than 0");

		if (configuration.containsKey(CONNECTION_LOST_TIMEOUT_SECONDS)) {
			connectionLostTimeoutSeconds = ValidationUtils.requireNonNegative(configuration.getInt(CONNECTION_LOST_TIMEOUT_SECONDS, DEFAULT_CONNECTION_LOST_TIMEOUT_SECONDS), CONNECTION_LOST_TIMEOUT_SECONDS + " must be non-negative");
			hasConnectionLostTimeout = true;
		}

		oauth = OAuthMaterial.builder().withKeycloakRealm(keycloakRealm).withKeycloakSession(keycloakSession).withConfiguration(ConfigurationUtils.getSubSet(configuration, OAUTH)).build();

		oauthEnabled = ValidationUtils.isNotNull(oauth) && oauth.isEnabled();

		HeaderUtils.warnAboutLostCharacters(customHeadersEntrySet, log);

		isUrlTemplated = TemplateUtils.containsTemplate(url);
		draft = WebSocketUtils.createDraft(configuration.getString(SUBPROTOCOL, "").trim());
		socketFactory = WebSocketUtils.createSocketFactory(tls);
	}
}
