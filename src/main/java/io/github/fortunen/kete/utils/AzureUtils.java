package io.github.fortunen.kete.utils;

import java.net.URI;
import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;
import java.util.function.Consumer;

import com.azure.core.credential.TokenCredential;
import com.azure.core.http.HttpClient;
import com.azure.core.http.netty.NettyAsyncHttpClientBuilder;
import com.azure.identity.DefaultAzureCredentialBuilder;
import com.azure.identity.ManagedIdentityCredentialBuilder;

import org.apache.commons.configuration2.MapConfiguration;

import io.github.fortunen.kete.DestinationConfig;
import io.github.fortunen.kete.TlsMaterial;
import io.netty.handler.ssl.SslContextBuilder;
import lombok.SneakyThrows;

public final class AzureUtils {

	private AzureUtils() {}

	public static final String ENDPOINT = "endpoint";
	public static final String CONNECTION_STRING = "connection-string";
	public static final String RESPONSE_TIMEOUT_SECONDS = "response-timeout-seconds";
	public static final String MANAGED_IDENTITY_CLIENT_ID = "managed-identity-client-id";

	// a connection string or an access key next to another authentication type is a mistake

	public static void validateAuthentication(String authenticationType, String primaryAuthenticationType, String primaryValue) {
		if (ValidationUtils.isNotBlank(authenticationType)) {
			ValidationUtils.requireTrue(ValidationUtils.isBlank(primaryValue) || authenticationType.equals(primaryAuthenticationType), "'" + primaryAuthenticationType + "' cannot be set when '" + DestinationConfig.AUTHENTICATION_TYPE + "' is '" + authenticationType + "'");
		}
	}

	// the primary authentication type has the name of the setting it needs (a connection string or an access key); it is the default when that setting is there

	public static void authenticate(String authenticationType, MapConfiguration configuration, String primaryAuthenticationType, String primaryValue, Consumer<String> onPrimaryValue, Consumer<TokenCredential> onTokenCredential) {

		ValidationUtils.requireNonNull(onPrimaryValue, "onPrimaryValue is required");

		if (ValidationUtils.isBlank(authenticationType)) {
			onPrimaryValue.accept(ValidationUtils.requireNonBlank(primaryValue, "'" + primaryAuthenticationType + "' or '" + DestinationConfig.AUTHENTICATION_TYPE + "' must be set"));
			return;
		}

		configureAuthentication(authenticationType, configuration, primaryAuthenticationType,
			() -> onPrimaryValue.accept(ValidationUtils.requireNonBlank(primaryValue, primaryAuthenticationType + " is required when " + DestinationConfig.AUTHENTICATION_TYPE + " is '" + primaryAuthenticationType + "'")),
			onTokenCredential);
	}

	public static Optional<String> getConnectionStringValue(String connectionString, String name) {

		ValidationUtils.requireNonNull(connectionString, "connectionString is required");

		return Arrays.stream(connectionString.split(";")).filter(part -> part.startsWith(name + "=")).map(part -> part.substring(name.length() + 1)).findFirst();
	}

	// the Azure clients for messaging accept an endpoint without a scheme

	public static URI parseEndpoint(String endpoint) {

		ValidationUtils.requireNonNull(endpoint, "endpoint is required");

		return URI.create(endpoint.contains("://") ? endpoint : "sb://" + endpoint);
	}

	// Java finds no host in a name with an underscore, which Docker Compose allows for services

	public static void requireEndpointHost(String connectionString) {
		getConnectionStringValue(connectionString, "Endpoint").filter(ValidationUtils::isNotBlank).ifPresent(endpoint ->
			ValidationUtils.requireNonBlank(parseEndpoint(endpoint.trim()).getHost(), "the Endpoint in " + CONNECTION_STRING + " must have a host name of letters, digits, '-' and '.' (an underscore is not allowed)"));
	}

	// with an identity instead of a connection string, the endpoint has to be configured

	public static String requireEndpoint(String endpoint, String authenticationType) {

		ValidationUtils.requireNonBlank(endpoint, ENDPOINT + " is required when " + DestinationConfig.AUTHENTICATION_TYPE + " is '" + authenticationType + "'");

		return ValidationUtils.requireValidUrl(endpoint, ENDPOINT + " must be a valid absolute URL");
	}

	public static void configureAuthentication(String authenticationType, MapConfiguration configuration, String primaryAuthenticationType, Runnable onPrimaryAuth, Consumer<TokenCredential> onTokenCredential) {

		if (authenticationType.equals(primaryAuthenticationType)) {
			onPrimaryAuth.run();
			return;
		}

		if ("managed-identity".equals(authenticationType)) {
			onTokenCredential.accept(createManagedIdentityCredential(configuration));
			return;
		}

		if ("default-azure-credential".equals(authenticationType)) {
			onTokenCredential.accept(createDefaultAzureCredential());
			return;
		}

		throw new IllegalStateException("unsupported authentication-type: '" + authenticationType + "' — valid options: " + primaryAuthenticationType + ", managed-identity, default-azure-credential");
	}

	public static TokenCredential createManagedIdentityCredential(MapConfiguration configuration) {

        var miBuilder = new ManagedIdentityCredentialBuilder();
		var clientId = configuration.getString(MANAGED_IDENTITY_CLIENT_ID, "").trim();

        if (ValidationUtils.isNotBlank(clientId)) {
			miBuilder.clientId(clientId);
		}

		return miBuilder.build();
	}

	public static TokenCredential createDefaultAzureCredential() {
		return new DefaultAzureCredentialBuilder().build();
	}

	// null when not configured: the Azure SDK then keeps its own limit (60 seconds)

	public static Duration getResponseTimeout(MapConfiguration configuration) {

		if (!configuration.containsKey(RESPONSE_TIMEOUT_SECONDS)) {
			return null;
		}

		return Duration.ofSeconds(ValidationUtils.requirePositive(configuration.getInt(RESPONSE_TIMEOUT_SECONDS), RESPONSE_TIMEOUT_SECONDS + " must be positive"));
	}

	@SneakyThrows
	public static HttpClient createHttpClient(TlsMaterial tls, Duration timeout, Duration responseTimeout) {
		if (tls.isEnabled()) {

            var sslBuilder = SslContextBuilder.forClient();

            if (ValidationUtils.isNotNull(tls.getTrustManagerFactory())) {
				sslBuilder.trustManager(tls.getTrustManagerFactory());
			}

			if (ValidationUtils.isNotNull(tls.getKeyManagerFactory())) {
				sslBuilder.keyManager(tls.getKeyManagerFactory());
			}

			var sslContext = sslBuilder.build();
			var reactorHttpClient = reactor.netty.http.client.HttpClient.create().secure(spec -> spec.sslContext(sslContext));

            return new NettyAsyncHttpClientBuilder(reactorHttpClient).connectTimeout(timeout).readTimeout(timeout).writeTimeout(timeout).responseTimeout(responseTimeout).build();

		} else {

			return new NettyAsyncHttpClientBuilder().connectTimeout(timeout).readTimeout(timeout).writeTimeout(timeout).responseTimeout(responseTimeout).build();

		}
	}
}
