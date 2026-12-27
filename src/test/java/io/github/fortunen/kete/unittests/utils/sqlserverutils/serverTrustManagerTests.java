package io.github.fortunen.kete.unittests.utils.sqlserverutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.assertArg;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.net.Socket;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.Properties;

import javax.net.ssl.SSLEngine;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.X509ExtendedTrustManager;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.SqlserverUtils;

public class serverTrustManagerTests {

	private final SSLSocket socket = mock(SSLSocket.class);
	private final X509Certificate[] chain = { mock(X509Certificate.class) };
	private final X509ExtendedTrustManager delegate = mock(X509ExtendedTrustManager.class);

	private SqlserverUtils.ServerTrustManager createTrustManager(boolean verifyHostname) {
		return new SqlserverUtils.ServerTrustManager(new SqlserverUtils.ConnectionMaterial(new Properties(), delegate, verifyHostname));
	}

	@Test
	public void shouldAskForTheHostnameCheckBeforeItChecksTheCertificate() throws Exception {

		// arrange

		when(socket.getSSLParameters()).thenReturn(new SSLParameters());

		// act

		createTrustManager(true).checkServerTrusted(chain, "ECDHE_RSA", socket);

		// assert

		var inOrder = inOrder(socket, delegate);
		inOrder.verify(socket).setSSLParameters(assertArg(parameters -> assertThat(parameters.getEndpointIdentificationAlgorithm()).isEqualTo("HTTPS")));
		inOrder.verify(delegate).checkServerTrusted(chain, "ECDHE_RSA", socket);
	}

	@Test
	public void shouldCheckOnlyTheCertificateWhenTheHostnameDoesNotMatter() throws Exception {

		// act

		createTrustManager(false).checkServerTrusted(chain, "ECDHE_RSA", socket);

		// assert

		verify(delegate).checkServerTrusted(chain, "ECDHE_RSA", socket);
		verifyNoInteractions(socket);
	}

	@Test
	public void shouldRefuseACertificateThatIsNotTrusted() throws Exception {

		// arrange

		var failure = new CertificateException("not trusted");
		doThrow(failure).when(delegate).checkServerTrusted(chain, "ECDHE_RSA", socket);

		// act

		var thrown = catchThrowable(() -> createTrustManager(false).checkServerTrusted(chain, "ECDHE_RSA", socket));

		// assert

		assertThat(thrown).isSameAs(failure);
	}

	@Test
	public void shouldReturnTheAcceptedIssuers() {

		// arrange

		when(delegate.getAcceptedIssuers()).thenReturn(chain);

		// act & assert

		assertThat(createTrustManager(false).getAcceptedIssuers()).isSameAs(chain);
	}

	// a check that cannot see the socket cannot see the hostname either, so it must not pass for one that did

	@Test
	public void shouldRefuseEveryCheckWithoutTheSocketOfTheServer() {

		// arrange

		var trustManager = createTrustManager(true);

		// act

		var server = catchThrowable(() -> trustManager.checkServerTrusted(chain, "ECDHE_RSA"));
		var serverEngine = catchThrowable(() -> trustManager.checkServerTrusted(chain, "ECDHE_RSA", mock(SSLEngine.class)));
		var client = catchThrowable(() -> trustManager.checkClientTrusted(chain, "ECDHE_RSA"));
		var clientSocket = catchThrowable(() -> trustManager.checkClientTrusted(chain, "ECDHE_RSA", mock(Socket.class)));
		var clientEngine = catchThrowable(() -> trustManager.checkClientTrusted(chain, "ECDHE_RSA", mock(SSLEngine.class)));

		// assert

		assertThat(server).isInstanceOf(UnsupportedOperationException.class);
		assertThat(serverEngine).isInstanceOf(UnsupportedOperationException.class);
		assertThat(client).isInstanceOf(UnsupportedOperationException.class);
		assertThat(clientSocket).isInstanceOf(UnsupportedOperationException.class);
		assertThat(clientEngine).isInstanceOf(UnsupportedOperationException.class);
	}
}
