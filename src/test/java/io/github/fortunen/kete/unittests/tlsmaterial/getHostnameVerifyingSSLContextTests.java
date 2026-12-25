package io.github.fortunen.kete.unittests.tlsmaterial;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.SSLServerSocketFactory;
import javax.net.ssl.SSLSocket;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;

class getHostnameVerifyingSSLContextTests {

	@Test
	void shouldCreateSocketsThatVerifyHostname() throws Exception {

		// arrange

		var tls = TlsMaterial.builder()
			.withEnabled(true)
			.build();

		// act

		var context = tls.getHostnameVerifyingSSLContext();

		// assert

		assertThat(context.getProtocol()).isEqualTo(tls.getKeyStoreAndTrustStoreSSLContext().getProtocol());
		assertThat(context.getProvider()).isEqualTo(tls.getKeyStoreAndTrustStoreSSLContext().getProvider());

		try (var socket = (SSLSocket) context.getSocketFactory().createSocket()) {
			assertThat(socket.getSSLParameters().getEndpointIdentificationAlgorithm()).isEqualTo("HTTPS");
		}
	}

	@Test
	void shouldShareEverythingElseWithOriginalContext() throws Exception {

		// arrange

		var original = mock(SSLContext.class);
		var engine = mock(SSLEngine.class);
		var engineForPeer = mock(SSLEngine.class);
		var serverSocketFactory = mock(SSLServerSocketFactory.class);
		var sessions = SSLContext.getDefault();
		when(original.createSSLEngine()).thenReturn(engine);
		when(original.createSSLEngine("broker", 4222)).thenReturn(engineForPeer);
		when(original.getServerSocketFactory()).thenReturn(serverSocketFactory);
		when(original.getClientSessionContext()).thenReturn(sessions.getClientSessionContext());
		when(original.getServerSessionContext()).thenReturn(sessions.getServerSessionContext());

		var tls = TlsMaterial.builder().build();
		tls.setKeyStoreAndTrustStoreSSLContext(original);

		// act

		var context = tls.getHostnameVerifyingSSLContext();

		// assert

		assertThat(context.createSSLEngine()).isSameAs(engine);
		assertThat(context.createSSLEngine("broker", 4222)).isSameAs(engineForPeer);
		assertThat(context.getServerSocketFactory()).isSameAs(serverSocketFactory);
		assertThat(context.getClientSessionContext()).isSameAs(sessions.getClientSessionContext());
		assertThat(context.getServerSessionContext()).isSameAs(sessions.getServerSessionContext());
	}

	@Test
	void shouldKeepVerifyingWhenInitializedAgain() throws Exception {

		// arrange

		var tls = TlsMaterial.builder()
			.withEnabled(true)
			.build();
		var context = tls.getHostnameVerifyingSSLContext();

		// act

		context.init(null, null, null);

		// assert

		try (var socket = (SSLSocket) context.getSocketFactory().createSocket()) {
			assertThat(socket.getSSLParameters().getEndpointIdentificationAlgorithm()).isEqualTo("HTTPS");
		}
	}
}
