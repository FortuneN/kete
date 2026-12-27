package io.github.fortunen.kete.unittests.utils.okhttputils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;

import javax.net.ssl.SSLHandshakeException;
import javax.net.ssl.SSLPeerUnverifiedException;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.testutils.RecordingHttpServer;
import io.github.fortunen.kete.utils.OkHttpUtils;
import okhttp3.OkHttpClient;
import okhttp3.Request;

public class applyTlsTests {

	private static TlsMaterial createTls(String serverHostName) {
		return TlsMaterial.builder().withEnabled(true).withServerHostNames(new String[] { serverHostName }).build();
	}

	private static int get(OkHttpClient client, String url) throws IOException {
		try (var response = client.newCall(new Request.Builder().url(url).build()).execute()) {
			return response.code();
		} finally {
			client.connectionPool().evictAll();
			client.dispatcher().executorService().shutdown();
		}
	}

	@Test
	public void shouldTrustTheCertificatesOfTheTlsMaterialAndSendItsClientCertificate() throws Exception {

		// arrange

		var tls = createTls("127.0.0.1");
		var clientBuilder = new OkHttpClient.Builder();
		tls.setVerifyHostname(true);

		try (var server = new RecordingHttpServer(204, "", tls.getServerKeyStoreSSLContext())) {

			// act

			OkHttpUtils.applyTls(clientBuilder, tls.getKeyStoreAndTrustStoreSSLContext(), tls);

			// assert

			assertThat(get(clientBuilder.build(), server.getUrl())).isEqualTo(204);
			assertThat(server.takeRequest().clientCertificate()).isEqualTo(tls.getKeyStore().getCertificate("client-key"));
		}
	}

	@Test
	public void shouldNotTrustAnUnknownCertificate() throws Exception {

		// arrange

		var tls = TlsMaterial.builder().withEnabled(true).build();
		var clientBuilder = new OkHttpClient.Builder();

		try (var server = new RecordingHttpServer(204, "", createTls("127.0.0.1").getServerKeyStoreSSLContext())) {

			// act

			OkHttpUtils.applyTls(clientBuilder, tls.getKeyStoreAndTrustStoreSSLContext(), tls);

			// assert

			var thrown = catchThrowable(() -> get(clientBuilder.build(), server.getUrl()));
			assertThat(thrown).isInstanceOf(SSLHandshakeException.class);
			assertThat(server.getRequestCount()).isZero();
		}
	}

	@Test
	public void shouldAcceptACertificateForAnotherHostWhenHostnamesAreNotVerified() throws Exception {

		// arrange

		var tls = createTls("other-host.example");
		var clientBuilder = new OkHttpClient.Builder();

		try (var server = new RecordingHttpServer(204, "", tls.getServerKeyStoreSSLContext())) {

			// act

			OkHttpUtils.applyTls(clientBuilder, tls.getKeyStoreAndTrustStoreSSLContext(), tls);

			// assert

			assertThat(get(clientBuilder.build(), server.getUrl())).isEqualTo(204);
		}
	}

	@Test
	public void shouldRejectACertificateForAnotherHostWhenHostnamesAreVerified() throws Exception {

		// arrange

		var tls = createTls("other-host.example");
		var clientBuilder = new OkHttpClient.Builder();
		tls.setVerifyHostname(true);

		try (var server = new RecordingHttpServer(204, "", tls.getServerKeyStoreSSLContext())) {

			// act

			OkHttpUtils.applyTls(clientBuilder, tls.getKeyStoreAndTrustStoreSSLContext(), tls);

			// assert

			var client = clientBuilder.build();
			var thrown = catchThrowable(() -> get(client, server.getUrl()));
			assertThat(thrown).isInstanceOf(SSLPeerUnverifiedException.class);
			assertThat(client.hostnameVerifier()).isSameAs(new OkHttpClient().hostnameVerifier());
			assertThat(server.getRequestCount()).isZero();
		}
	}

	@Test
	public void shouldKeepTheCertificatesOfTheSystemWithoutTrustManagers() throws Exception {

		// arrange

		var tls = mock(TlsMaterial.class);
		var clientBuilder = new OkHttpClient.Builder();
		var serverTls = createTls("127.0.0.1");
		when(tls.isVerifyHostname()).thenReturn(true);

		try (var server = new RecordingHttpServer(204, "", serverTls.getServerKeyStoreSSLContext())) {

			// act

			OkHttpUtils.applyTls(clientBuilder, serverTls.getKeyStoreAndTrustStoreSSLContext(), tls);

			// assert

			var thrown = catchThrowable(() -> get(clientBuilder.build(), server.getUrl()));
			assertThat(thrown).isInstanceOf(SSLHandshakeException.class);
			assertThat(server.getRequestCount()).isZero();
		}
	}

	@Test
	public void shouldThrowWhenClientBuilderNull() {

		// arrange

		var tls = TlsMaterial.builder().withEnabled(true).build();

		// act

		var thrown = catchThrowable(() -> OkHttpUtils.applyTls(null, tls.getKeyStoreAndTrustStoreSSLContext(), tls));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("clientBuilder is required");
	}

	@Test
	public void shouldThrowWhenSslContextNull() {

		// act

		var thrown = catchThrowable(() -> OkHttpUtils.applyTls(new OkHttpClient.Builder(), null, TlsMaterial.builder().build()));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("sslContext is required");
	}

	@Test
	public void shouldThrowWhenTlsNull() {

		// arrange

		var tls = TlsMaterial.builder().withEnabled(true).build();

		// act

		var thrown = catchThrowable(() -> OkHttpUtils.applyTls(new OkHttpClient.Builder(), tls.getKeyStoreAndTrustStoreSSLContext(), null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("tls is required");
	}
}
