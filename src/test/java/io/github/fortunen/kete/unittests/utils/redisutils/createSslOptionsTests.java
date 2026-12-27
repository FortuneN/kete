package io.github.fortunen.kete.unittests.utils.redisutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.io.IOException;
import java.net.InetAddress;
import java.security.cert.Certificate;
import java.util.concurrent.CompletableFuture;

import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLSocket;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.utils.RedisUtils;
import io.netty.handler.ssl.JdkSslContext;

public class createSslOptionsTests {

	private static CompletableFuture<Certificate> acceptAndReturnCertificateOfClient(SSLServerSocket serverSocket) {
		return CompletableFuture.supplyAsync(() -> {
			try (var connection = (SSLSocket) serverSocket.accept()) {
				connection.startHandshake();
				return connection.getSession().getPeerCertificates()[0];
			} catch (IOException exception) {
				throw new IllegalStateException(exception);
			}
		});
	}

	@Test
	public void shouldTrustTheCertificatesOfTheTlsMaterialAndPresentItsOwn() throws Exception {

		// arrange - only this trust store knows the authority of the server, and the server demands a certificate

		var tls = TlsMaterial.builder().withEnabled(true).withServerHostNames(new String[] { "localhost" }).withKeyPassword("secret").withKeyStorePassword("secret").build();

		try (var serverSocket = (SSLServerSocket) tls.getServerKeyStoreSSLContext().getServerSocketFactory().createServerSocket(0, 0, InetAddress.getLoopbackAddress())) {

			serverSocket.setNeedClientAuth(true);
			var certificateOfClient = acceptAndReturnCertificateOfClient(serverSocket);

			// act

			var sslContext = (JdkSslContext) RedisUtils.createSslOptions(tls).createSslContextBuilder().build();

			// assert

			try (var socket = (SSLSocket) sslContext.context().getSocketFactory().createSocket(serverSocket.getInetAddress(), serverSocket.getLocalPort())) {
				socket.startHandshake();
				assertThat(socket.getSession().getPeerCertificates()[0]).isEqualTo(tls.getTrustStore().getCertificate("server-certificate"));
				assertThat(certificateOfClient.join()).isEqualTo(tls.getTrustStore().getCertificate("client-certificate"));
			}
		}
	}

	@Test
	public void shouldThrowWhenTlsNull() {

		// act

		var thrown = catchThrowable(() -> RedisUtils.createSslOptions(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("tls is required");
	}
}
