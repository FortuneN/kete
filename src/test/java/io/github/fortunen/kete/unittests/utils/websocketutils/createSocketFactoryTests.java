package io.github.fortunen.kete.unittests.utils.websocketutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import javax.net.ssl.SSLHandshakeException;
import javax.net.ssl.SSLSocket;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.testutils.RecordingHttpServer;
import io.github.fortunen.kete.utils.WebSocketUtils;

public class createSocketFactoryTests {

	private static TlsMaterial createTls(String serverHostName, boolean verifyHostname) {

		var tls = TlsMaterial.builder().withEnabled(true).withServerHostNames(new String[] { serverHostName }).build();

		tls.setVerifyHostname(verifyHostname);

		return tls;
	}

	private static Throwable handshake(TlsMaterial clientTls, TlsMaterial serverTls) throws Exception {

		try (var server = new RecordingHttpServer(200, "", serverTls.getServerKeyStoreSSLContext())) {

			var port = Integer.parseInt(server.getUrl().substring("https://127.0.0.1:".length()));

			try (var socket = (SSLSocket) WebSocketUtils.createSocketFactory(clientTls).createSocket("127.0.0.1", port)) {
				return catchThrowable(socket::startHandshake);
			}
		}
	}

	@Test
	public void shouldTrustTheCertificatesOfTheTlsMaterial() throws Exception {

		// arrange

		var lenientTls = createTls("127.0.0.1", false);
		var strictTls = createTls("127.0.0.1", true);

		// act

		var lenient = handshake(lenientTls, lenientTls);
		var strict = handshake(strictTls, strictTls);

		// assert

		assertThat(lenient).isNull();
		assertThat(strict).isNull();
	}

	@Test
	public void shouldNotTrustAnUnknownCertificate() throws Exception {

		// arrange

		var serverTls = createTls("127.0.0.1", false);

		// act

		var thrown = handshake(TlsMaterial.builder().withEnabled(true).build(), serverTls);

		// assert

		assertThat(thrown).isInstanceOf(SSLHandshakeException.class);
	}

	@Test
	public void shouldVerifyTheHostnameOnlyWhenConfigured() throws Exception {

		// arrange

		var lenientTls = createTls("other-host.example", false);
		var strictTls = createTls("other-host.example", true);

		// act

		var lenient = handshake(lenientTls, lenientTls);
		var strict = handshake(strictTls, strictTls);

		// assert

		assertThat(lenient).isNull();
		assertThat(strict).isInstanceOf(SSLHandshakeException.class);
	}

	@Test
	public void shouldCreateNoSocketFactoryWithoutTls() {

		// arrange

		var tls = TlsMaterial.builder().build();
		var strictTls = TlsMaterial.builder().build();
		strictTls.setVerifyHostname(true);

		// act

		var socketFactory = WebSocketUtils.createSocketFactory(tls);
		var strictSocketFactory = WebSocketUtils.createSocketFactory(strictTls);

		// assert

		assertThat(socketFactory).isNull();
		assertThat(strictSocketFactory).isNull();
	}

	@Test
	public void shouldThrowWhenTlsNull() {

		// act

		var thrown = catchThrowable(() -> WebSocketUtils.createSocketFactory(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("tls is required");
	}
}
