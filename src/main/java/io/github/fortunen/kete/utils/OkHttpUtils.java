package io.github.fortunen.kete.utils;

import java.util.Map;

import javax.net.ssl.SSLContext;
import javax.net.ssl.X509TrustManager;

import io.github.fortunen.kete.TlsMaterial;
import okhttp3.Headers;
import okhttp3.OkHttpClient;

public final class OkHttpUtils {

	private OkHttpUtils() {}

	// OkHttp refuses a wrong header only while it connects, and then shows its value, which may be a secret

	public static void requireValidHeaders(Map<String, String> customHeaders) {

		ValidationUtils.requireNonNull(customHeaders, "customHeaders is required");

		for (var entry : customHeaders.entrySet()) {
			try {
				Headers.of(entry.getKey(), entry.getValue());
			} catch (IllegalArgumentException exception) {
				throw new IllegalStateException("the header '" + entry.getKey() + "' cannot be sent: it has characters that HTTP does not allow");
			}
		}
	}

	public static void applyTls(OkHttpClient.Builder clientBuilder, SSLContext sslContext, TlsMaterial tls) {

		ValidationUtils.requireNonNull(clientBuilder, "clientBuilder is required");
		ValidationUtils.requireNonNull(sslContext, "sslContext is required");
		ValidationUtils.requireNonNull(tls, "tls is required");

		if (ValidationUtils.isNotNull(tls.getTrustManagerFactory())) {
			clientBuilder.sslSocketFactory(sslContext.getSocketFactory(), (X509TrustManager) tls.getTrustManagerFactory().getTrustManagers()[0]);
		}

		if (!tls.isVerifyHostname()) {
			clientBuilder.hostnameVerifier((hostname, session) -> true);
		}
	}
}
