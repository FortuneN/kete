package io.github.fortunen.kete.unittests.tlsmaterial;

import static org.assertj.core.api.Assertions.assertThat;

import javax.net.ssl.SSLSocket;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;

class getHostnameVerifyingSocketFactoryTests {

	@Test
	void shouldCreateUnconnectedSocketThatVerifiesHostname() throws Exception {

		// arrange

		var tls = TlsMaterial.builder()
			.withEnabled(true)
			.build();

		// act

		try (var socket = tls.getHostnameVerifyingSocketFactory().createSocket()) {

			// assert

			assertThat(socket).isInstanceOf(SSLSocket.class);
			assertThat(((SSLSocket) socket).getSSLParameters().getEndpointIdentificationAlgorithm()).isEqualTo("HTTPS");
		}
	}
}
