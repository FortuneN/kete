package io.github.fortunen.kete.utils;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.apache.commons.configuration2.MapConfiguration;
import org.keycloak.models.KeycloakSession;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.DestinationConfig;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.OAuthMaterial;
import io.github.fortunen.kete.TlsMaterial;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;

// the HTTP-based destinations (HTTP, SOAP) share one way of resolving their endpoint, authentication and client

@Slf4j
public final class HttpEndpointUtils {

	private HttpEndpointUtils() {}

	public static final String URL = "url";
	public static final String HOST = "host";
	public static final String PORT = "port";
	public static final String OAUTH = "oauth";
	public static final String AUTHORIZATION = HeaderUtils.AUTHORIZATION;
	public static final String CONTENT_ENCODING = "Content-Encoding";
	public static final String CONTENT_TRANSFER_ENCODING = "Content-Transfer-Encoding";
	public static final String MESSAGE_HEADER_CONTENT_TYPE = "Content-Type";
	public static final String MESSAGE_HEADER_EVENT_TYPE = "x-" + Constants.MESSAGE_HEADER_EVENT_TYPE;
	public static final String MESSAGE_HEADER_EVENT_KIND = "x-" + Constants.MESSAGE_HEADER_EVENT_KIND;
	public static final int DEFAULT_HTTP_PORT = 80;
	public static final int DEFAULT_HTTPS_PORT = 443;
	public static final String API_KEY_VALUE = "api-key-value";
	public static final String BASIC_USERNAME = "basic-username";
	public static final String BASIC_PASSWORD = "basic-password";
	public static final String PATH_AND_QUERY = "path-and-query";
	public static final String X_API_KEY_VALUE = "x-api-key-value";

	public record Endpoint(String url, String urlFromConfig, URI parsedUri, String scheme, String host, int port, String path, String query, String pathAndQuery,
		boolean hasHost, boolean hasPort, boolean hasPath, boolean hasTlsEnabled, boolean tlsFromUrl, MapConfiguration tlsConfig, TlsMaterial tls, boolean urlTemplated) {}

	public record Authentication(String headerName, String headerValue, OAuthMaterial oauth, boolean oauthEnabled) {}

	// `url` wins over host/port/path-and-query/tls.enabled; an https url turns TLS on (and http turns it off) by rebuilding the TLS material

	public static Endpoint resolveEndpoint(MapConfiguration configuration, TlsMaterial tls) {

		ValidationUtils.requireNonNull(configuration, "configuration is required");
		ValidationUtils.requireNonNull(tls, "tls is required");

		var urlFromConfig = configuration.getString(URL, "").trim();

		URI parsedUri = null;
		MapConfiguration tlsConfig = null;
		var hasHost = false;
		var hasPort = false;
		var hasPath = false;
		var hasTlsEnabled = false;
		var tlsFromUrl = false;
		String path = null;
		String query = null;
		String scheme;
		String host;
		String pathAndQuery;
		int port;

		if (ValidationUtils.isNotBlank(urlFromConfig)) {

			parsedUri = URI.create(TemplateUtils.maskTemplates(urlFromConfig));
			hasPort = configuration.containsKey(PORT);
			hasHost = ValidationUtils.isNotBlank(configuration.getString(HOST, "").trim());
			hasTlsEnabled = ConfigurationUtils.getSubSet(configuration, DestinationConfig.TLS).containsKey("enabled");
			hasPath = ValidationUtils.isNotBlank(configuration.getString(PATH_AND_QUERY, "").trim());

			if (hasHost || hasPort || hasPath || hasTlsEnabled) {
				log.warn("Both 'url' and individual properties (host/port/path-and-query/tls.enabled) are specified. The 'url' property takes precedence and overrides: " + (hasHost ? "host " : "") + (hasPort ? "port " : "") + (hasPath ? "path-and-query " : "") + (hasTlsEnabled ? "tls.enabled" : ""));
			}

			HeaderUtils.warnAboutCredentialsInUrl(parsedUri, DestinationConfig.AUTHENTICATION_TYPE + "=basic with " + BASIC_USERNAME + " and " + BASIC_PASSWORD, log);

			scheme = parsedUri.getScheme();

			ValidationUtils.requireTrue("http".equals(scheme) || "https".equals(scheme), "url scheme must be 'http' or 'https'");

			tlsFromUrl = "https".equals(scheme);

			if (tlsFromUrl != tls.isEnabled()) {
				tlsConfig = ConfigurationUtils.getSubSet(configuration, DestinationConfig.TLS);
				tlsConfig.getMap().put("enabled", String.valueOf(tlsFromUrl));
				tls = TlsMaterial.builder().withConfiguration(tlsConfig).build();
			}

			host = ValidationUtils.requireNonBlank(parsedUri.getHost(), "url must contain a valid host");

			port = parsedUri.getPort();

			if (port <= 0) {
				port = tlsFromUrl ? DEFAULT_HTTPS_PORT : DEFAULT_HTTP_PORT;
			}

			path = parsedUri.getRawPath();
			query = parsedUri.getRawQuery();

			pathAndQuery = ValidationUtils.isBlank(path) ? "/" : path;

			if (ValidationUtils.isNotBlank(query)) {
				pathAndQuery = pathAndQuery + "?" + query;
			}

		} else {

			host = ValidationUtils.requireNonBlank(configuration.getString(HOST, "").trim(), HOST + " is required");
			scheme = tls.isEnabled() ? "https" : "http";
			port = ValidationUtils.requireValidPort(configuration.getInt(PORT, tls.isEnabled() ? DEFAULT_HTTPS_PORT : DEFAULT_HTTP_PORT), PORT);

			pathAndQuery = configuration.getString(PATH_AND_QUERY, "").trim();

			if (ValidationUtils.isBlank(pathAndQuery)) {
				pathAndQuery = "/";
			}

			if (!pathAndQuery.startsWith("/")) {
				pathAndQuery = "/" + pathAndQuery;
			}
		}

		var url = "/".equals(pathAndQuery) ? scheme + "://" + host + ":" + port : scheme + "://" + host + ":" + port + pathAndQuery;

		// a templated url keeps its placeholders (they are substituted per event)

		if (TemplateUtils.containsTemplate(urlFromConfig)) {
			url = urlFromConfig;
		}

		return new Endpoint(url, urlFromConfig, parsedUri, scheme, host, port, path, query, pathAndQuery, hasHost, hasPort, hasPath, hasTlsEnabled, tlsFromUrl, tlsConfig, tls, TemplateUtils.containsTemplate(url));
	}

	public static Authentication resolveAuthentication(MapConfiguration configuration, String authenticationType, String keycloakRealm, KeycloakSession keycloakSession) {

		ValidationUtils.requireNonNull(configuration, "configuration is required");

		if (ValidationUtils.isBlank(authenticationType)) {
			return new Authentication(null, null, null, false);
		}

		return switch (authenticationType) {

			case "oauth" -> {
				var oauth = OAuthMaterial.builder().withKeycloakRealm(keycloakRealm).withKeycloakSession(keycloakSession).withConfiguration(ConfigurationUtils.getSubSet(configuration, OAUTH)).build();
				yield new Authentication(null, null, oauth, ValidationUtils.isNotNull(oauth) && oauth.isEnabled());
			}

			case "basic" -> {
				var username = ValidationUtils.requireNonBlank(configuration.getString(BASIC_USERNAME, "").trim(), BASIC_USERNAME + " is required when authentication-type is 'basic'");
				var password = ValidationUtils.requireNonBlank(configuration.getString(BASIC_PASSWORD, "").trim(), BASIC_PASSWORD + " is required when authentication-type is 'basic'");
				yield new Authentication(AUTHORIZATION, "Basic " + Base64.getEncoder().encodeToString((username + ":" + password).getBytes(StandardCharsets.UTF_8)), null, false);
			}

			case "api-key" -> new Authentication("Api-Key", ValidationUtils.requireNonBlank(configuration.getString(API_KEY_VALUE, "").trim(), API_KEY_VALUE + " is required when authentication-type is 'api-key'"), null, false);

			case "x-api-key" -> new Authentication("X-API-Key", ValidationUtils.requireNonBlank(configuration.getString(X_API_KEY_VALUE, "").trim(), X_API_KEY_VALUE + " is required when authentication-type is 'x-api-key'"), null, false);

			default -> throw new IllegalStateException(DestinationConfig.AUTHENTICATION_TYPE + " must be one of: oauth, basic, api-key, x-api-key");
		};
	}

	// the destination sets Content-Type, the x-event headers and the header of the authentication itself; user-supplied duplicates are dropped

	public static Set<Map.Entry<String, String>> filterCustomHeaders(Set<Map.Entry<String, String>> customHeaders, Authentication authentication) {

		ValidationUtils.requireNonNull(customHeaders, "customHeaders is required");
		ValidationUtils.requireNonNull(authentication, "authentication is required");

		var authenticationHeader = authentication.oauthEnabled() ? AUTHORIZATION : authentication.headerName();

		var filteredHeaders = customHeaders.stream()
			.filter(entry -> {
				var key = entry.getKey();
				return !MESSAGE_HEADER_CONTENT_TYPE.equalsIgnoreCase(key) && !MESSAGE_HEADER_EVENT_KIND.equalsIgnoreCase(key) && !MESSAGE_HEADER_EVENT_TYPE.equalsIgnoreCase(key) && !key.equalsIgnoreCase(authenticationHeader);
			})
			.collect(Collectors.toSet());

		filteredHeaders.forEach(HttpEndpointUtils::requireValidHeader);
		HeaderUtils.warnAboutLostCharacters(filteredHeaders, log);

		return filteredHeaders;
	}

	public static HttpClient.Builder createClientBuilder(int timeoutSeconds, TlsMaterial tls) {

		ValidationUtils.requirePositive(timeoutSeconds, "timeoutSeconds must be positive");
		ValidationUtils.requireNonNull(tls, "tls is required");

		var clientBuilder = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(timeoutSeconds));

		if (tls.isEnabled()) {
			clientBuilder.sslContext(tls.getKeyStoreAndTrustStoreSSLContext());
		}

		return clientBuilder;
	}

	// any answer proves the connection, whatever its status

	@SneakyThrows
	public static void verifyConnection(HttpClient httpClient, String uri, Duration timeout) {

		ValidationUtils.requireNonNull(httpClient, "httpClient is required");

		httpClient.send(createRequestBuilder(uri, timeout).GET().build(), HttpResponse.BodyHandlers.discarding());
	}

	// for the destinations whose own client cannot ask for a plain page

	public static void verifyConnection(String uri, Duration timeout, TlsMaterial tls) {

		ValidationUtils.requireNonNull(tls, "tls is required");

		var clientBuilder = HttpClient.newBuilder();

		if (tls.isEnabled()) {
			clientBuilder.sslContext(tls.getKeyStoreAndTrustStoreSSLContext());
		}

		try (var httpClient = clientBuilder.build()) {
			verifyConnection(httpClient, uri, timeout);
		}
	}

	public static HttpRequest.Builder createRequestBuilder(String uri, Duration timeout) {

		ValidationUtils.requireNonNull(uri, "uri is required");

		return HttpRequest.newBuilder().uri(URI.create(uri)).timeout(timeout);
	}

	// oauth is null when it is off; without either, the request goes out without authentication

	public static void addAuthentication(HttpRequest.Builder requestBuilder, OAuthMaterial oauth, String headerName, String headerValue) {

		ValidationUtils.requireNonNull(requestBuilder, "requestBuilder is required");

		if (ValidationUtils.isNotNull(oauth)) {
			requestBuilder.header(AUTHORIZATION, oauth.getAccessToken().toAuthorizationHeader());
		} else if (ValidationUtils.isNotNull(headerName)) {
			requestBuilder.header(headerName, headerValue);
		}
	}

	public static void addHeaders(HttpRequest.Builder requestBuilder, Set<Map.Entry<String, String>> customHeaders, EventMessage message, String contentType) {

		ValidationUtils.requireNonNull(requestBuilder, "requestBuilder is required");
		ValidationUtils.requireNonNull(customHeaders, "customHeaders is required");
		ValidationUtils.requireNonNull(message, "message is required");

		for (var entry : customHeaders) {
			requestBuilder.header(entry.getKey(), entry.getValue());
		}

		requestBuilder
			.header(MESSAGE_HEADER_EVENT_KIND, message.kind())
			.header(MESSAGE_HEADER_EVENT_TYPE, message.eventType())
			.header(MESSAGE_HEADER_CONTENT_TYPE, contentType);
	}

	// both encodings are optional (null)

	public static void addEncodingHeaders(HttpRequest.Builder requestBuilder, String contentEncoding, String contentTransferEncoding) {

		ValidationUtils.requireNonNull(requestBuilder, "requestBuilder is required");

		if (ValidationUtils.isNotNull(contentEncoding)) {
			requestBuilder.header(CONTENT_ENCODING, contentEncoding);
		}

		if (ValidationUtils.isNotNull(contentTransferEncoding)) {
			requestBuilder.header(CONTENT_TRANSFER_ENCODING, contentTransferEncoding);
		}
	}

	@SneakyThrows
	public static void send(HttpClient httpClient, HttpRequest request) {

		ValidationUtils.requireNonNull(httpClient, "httpClient is required");

		var response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

		ValidationUtils.requireTrue(response.statusCode() >= 200 && response.statusCode() < 300, () -> new IOException("HTTP " + response.statusCode() + " : " + response.body()));
	}

	// asks the client itself, but not only when the first event is sent; its own message can contain the value, which may be a secret

	private static void requireValidHeader(Map.Entry<String, String> header) {
		try {
			HttpRequest.newBuilder().header(header.getKey(), header.getValue());
		} catch (IllegalArgumentException exception) {
			throw new IllegalStateException("the header '" + header.getKey() + "' cannot be sent: it has characters that HTTP does not allow, or a name that only the HTTP client may set");
		}
	}
}
