package io.github.fortunen.kete.unittests.tlsmaterial;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.net.InetAddress;
import java.net.Socket;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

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

	@Test
	void shouldVerifyHostnameOnEverySocketItCreates() throws Exception {

		// arrange

		var delegate = mock(SSLSocketFactory.class);
		var tls = createTlsMaterialWith(delegate);
		var plainSocket = mock(Socket.class);
		var remote = InetAddress.getLoopbackAddress();
		var local = InetAddress.getByAddress(new byte[] { 127, 0, 0, 2 });

		var layered = createUnconnectedSocket();
		var byName = createUnconnectedSocket();
		var byNameFromLocal = createUnconnectedSocket();
		var byAddress = createUnconnectedSocket();
		var byAddressFromLocal = createUnconnectedSocket();
		when(delegate.createSocket(plainSocket, "broker", 4222, true)).thenReturn(layered);
		when(delegate.createSocket("broker", 4222)).thenReturn(byName);
		when(delegate.createSocket("broker", 4222, local, 5000)).thenReturn(byNameFromLocal);
		when(delegate.createSocket(remote, 4222)).thenReturn(byAddress);
		when(delegate.createSocket(remote, 4222, local, 5000)).thenReturn(byAddressFromLocal);

		// act

		var factory = tls.getHostnameVerifyingSocketFactory();

		// assert

		assertThat(factory.createSocket(plainSocket, "broker", 4222, true)).isSameAs(layered);
		assertThat(factory.createSocket("broker", 4222)).isSameAs(byName);
		assertThat(factory.createSocket("broker", 4222, local, 5000)).isSameAs(byNameFromLocal);
		assertThat(factory.createSocket(remote, 4222)).isSameAs(byAddress);
		assertThat(factory.createSocket(remote, 4222, local, 5000)).isSameAs(byAddressFromLocal);
		assertThat(new SSLSocket[] { layered, byName, byNameFromLocal, byAddress, byAddressFromLocal })
			.extracting(socket -> socket.getSSLParameters().getEndpointIdentificationAlgorithm())
			.containsOnly("HTTPS");
	}

	@Test
	void shouldOfferCipherSuitesOfTlsMaterial() {

		// arrange

		var delegate = mock(SSLSocketFactory.class);
		when(delegate.getDefaultCipherSuites()).thenReturn(new String[] { "TLS_AES_256_GCM_SHA384" });
		when(delegate.getSupportedCipherSuites()).thenReturn(new String[] { "TLS_AES_256_GCM_SHA384", "TLS_AES_128_GCM_SHA256" });

		// act

		var factory = createTlsMaterialWith(delegate).getHostnameVerifyingSocketFactory();

		// assert

		assertThat(factory.getDefaultCipherSuites()).containsExactly("TLS_AES_256_GCM_SHA384");
		assertThat(factory.getSupportedCipherSuites()).containsExactly("TLS_AES_256_GCM_SHA384", "TLS_AES_128_GCM_SHA256");
	}

	private static TlsMaterial createTlsMaterialWith(SSLSocketFactory socketFactory) {

		var sslContext = mock(SSLContext.class);
		when(sslContext.getSocketFactory()).thenReturn(socketFactory);

		var tls = TlsMaterial.builder().build();
		tls.setKeyStoreAndTrustStoreSSLContext(sslContext);

		return tls;
	}

	private static SSLSocket createUnconnectedSocket() throws Exception {
		return (SSLSocket) SSLContext.getDefault().getSocketFactory().createSocket();
	}
}
