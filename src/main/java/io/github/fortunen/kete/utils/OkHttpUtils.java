package io.github.fortunen.kete.utils;

import javax.net.ssl.SSLContext;
import javax.net.ssl.X509TrustManager;

import io.github.fortunen.kete.TlsMaterial;
import okhttp3.OkHttpClient;

public final class OkHttpUtils {

	private OkHttpUtils() {}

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
