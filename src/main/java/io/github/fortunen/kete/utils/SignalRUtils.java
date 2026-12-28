package io.github.fortunen.kete.utils;

import java.util.Map;
import java.util.concurrent.TimeUnit;

import com.microsoft.signalr.HttpHubConnectionBuilder;
import com.microsoft.signalr.HubConnection;
import com.microsoft.signalr.HubConnectionBuilder;
import com.microsoft.signalr.HubConnectionState;

import io.github.fortunen.kete.OAuthMaterial;
import io.github.fortunen.kete.TlsMaterial;
import io.reactivex.rxjava3.core.Single;

public final class SignalRUtils {

	private SignalRUtils() {}

	// oauth is null when it is off; it wins over the access token

	public static HttpHubConnectionBuilder createConnectionBuilder(String url, Map<String, String> customHeaders, OAuthMaterial oauth, String accessToken, int timeoutSeconds, TlsMaterial tls) {

		ValidationUtils.requireNonNull(customHeaders, "customHeaders is required");
		ValidationUtils.requireNonNull(tls, "tls is required");

		var builder = HubConnectionBuilder.create(url);
		var hasToken = ValidationUtils.isNotNull(oauth) || ValidationUtils.isNotBlank(accessToken);
		var headers = hasToken ? HeaderUtils.withoutHeader(customHeaders, HeaderUtils.AUTHORIZATION) : customHeaders;

		OkHttpUtils.requireValidHeaders(headers);

		for (var entry : headers.entrySet()) {
			builder.withHeader(entry.getKey(), entry.getValue());
		}

		if (ValidationUtils.isNotNull(oauth)) {
			builder.withAccessTokenProvider(Single.fromCallable(() -> oauth.getAccessToken().getValue()));
		} else if (ValidationUtils.isNotBlank(accessToken)) {
			builder.withAccessTokenProvider(Single.just(accessToken));
		}

		builder.withHandshakeResponseTimeout(timeoutSeconds * 1000L);

		if (tls.isEnabled()) {
			var sslContext = tls.getKeyStoreAndTrustStoreSSLContext();
			builder.setHttpClientBuilderCallback(clientBuilder -> OkHttpUtils.applyTls(clientBuilder, sslContext, tls));
		}

		return builder;
	}

	public static void connect(HubConnection hubConnection, int timeoutSeconds) {

		ValidationUtils.requireNonNull(hubConnection, "hubConnection is required");

		var connected = hubConnection.start().blockingAwait(timeoutSeconds, TimeUnit.SECONDS);

		ValidationUtils.requireTrue(connected, "failed to connect to SignalR hub within " + timeoutSeconds + " seconds");
	}

	// getConnectionState() is a plain field read without a lock, and a stale read is harmless; the Java client never reconnects by itself, so DISCONNECTED is final

	public static boolean isConnected(HubConnection hubConnection) {

		ValidationUtils.requireNonNull(hubConnection, "hubConnection is required");

		return hubConnection.getConnectionState() == HubConnectionState.CONNECTED;
	}

	public static void close(HubConnection hubConnection, int timeoutSeconds) {

		if (ValidationUtils.isNull(hubConnection)) {
			return;
		}

		try {
			hubConnection.stop().blockingAwait(timeoutSeconds, TimeUnit.SECONDS);
		} catch (Exception ignored) {
			// best-effort cleanup
		}
	}
}
