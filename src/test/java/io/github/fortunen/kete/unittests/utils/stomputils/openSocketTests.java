package io.github.fortunen.kete.unittests.utils.stomputils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.net.ConnectException;

import javax.net.SocketFactory;
import javax.net.ssl.SSLHandshakeException;
import javax.net.ssl.SSLSocket;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.testutils.SilentServer;
import io.github.fortunen.kete.testutils.TlsServer;
import io.github.fortunen.kete.utils.StompUtils;

public class openSocketTests {

	private static final byte[] FRAME = { 'S', 'E', 'N', 'D' };

	private static TlsMaterial createTls(String serverHostName, boolean verifyHostname) {

		var tls = TlsServer.createTls(serverHostName);
		tls.setVerifyHostname(verifyHostname);

		return tls;
	}

	private static byte[] sendFrame(TlsMaterial tls) throws Exception {
		try (var server = new TlsServer(tls, FRAME.length); var socket = StompUtils.openSocket(StompUtils.createSocketFactory(tls), server.getHost(), server.getPort(), 5, tls)) {

			socket.getOutputStream().write(FRAME);

			return server.getFirstBytes();
		}
	}

	@Test
	public void shouldConnectWithTheReadTimeout() throws Exception {

		// arrange - the wish to verify a hostname means nothing without TLS

		var tls = TlsMaterial.builder().build();
		tls.setVerifyHostname(true);

		try (var server = new SilentServer()) {

			// act

			try (var socket = StompUtils.openSocket(SocketFactory.getDefault(), server.getHost(), server.getPort(), 7, tls)) {

				// assert

				assertThat(socket.isConnected()).isTrue();
				assertThat(socket.getPort()).isEqualTo(server.getPort());
				assertThat(socket.getSoTimeout()).isEqualTo(7_000);
			}
		}
	}

	@Test
	public void shouldUseTheReadTimeoutForTlsAsWell() throws Exception {

		// arrange

		var tls = TlsMaterial.builder().withEnabled(true).build();

		try (var server = new SilentServer()) {

			// act

			try (var socket = StompUtils.openSocket(StompUtils.createSocketFactory(tls), server.getHost(), server.getPort(), 7, tls)) {

				// assert

				assertThat(socket).isInstanceOf(SSLSocket.class);
				assertThat(socket.getSoTimeout()).isEqualTo(7_000);
			}
		}
	}

	@Test
	public void shouldAcceptTheCertificateOfTheHost() throws Exception {

		// arrange

		var tls = createTls("127.0.0.1", true);

		// act & assert

		assertThat(sendFrame(tls)).isEqualTo(FRAME);
	}

	@Test
	public void shouldAcceptTheCertificateOfAnotherHostUnlessTheHostnameIsVerified() throws Exception {

		// arrange

		var tls = createTls("another.example", false);

		// act & assert

		assertThat(sendFrame(tls)).isEqualTo(FRAME);
	}

	@Test
	public void shouldRefuseTheCertificateOfAnotherHostWhenTheHostnameIsVerified() {

		// arrange

		var tls = createTls("another.example", true);

		// act

		var thrown = catchThrowable(() -> sendFrame(tls));

		// assert

		assertThat(thrown).isInstanceOf(SSLHandshakeException.class);
	}

	@Test
	public void shouldPassOnThatTheBrokerCannotBeReached() throws Exception {

		// arrange

		var socketFactory = mock(SocketFactory.class);
		var refusal = new ConnectException("Connection refused");
		when(socketFactory.createSocket("broker.example", 61613)).thenThrow(refusal);

		// act

		var thrown = catchThrowable(() -> StompUtils.openSocket(socketFactory, "broker.example", 61613, 30, TlsMaterial.builder().build()));

		// assert

		assertThat(thrown).isSameAs(refusal);
	}

	@Test
	public void shouldThrowWhenSocketFactoryNull() {

		// act

		var thrown = catchThrowable(() -> StompUtils.openSocket(null, "broker.example", 61613, 30, TlsMaterial.builder().build()));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("socketFactory is required");
	}

	@Test
	public void shouldNotOverflowWithTheLongestReadTimeout() throws Exception {

		// arrange

		var tls = TlsMaterial.builder().build();

		try (var server = new SilentServer()) {

			// act

			try (var socket = StompUtils.openSocket(SocketFactory.getDefault(), server.getHost(), server.getPort(), Integer.MAX_VALUE, tls)) {

				// assert

				assertThat(socket.getSoTimeout()).isEqualTo(Integer.MAX_VALUE);
			}
		}
	}
}
