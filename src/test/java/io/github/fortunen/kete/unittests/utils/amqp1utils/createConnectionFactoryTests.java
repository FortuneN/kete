package io.github.fortunen.kete.unittests.utils.amqp1utils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.nio.charset.StandardCharsets;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLHandshakeException;

import org.apache.qpid.jms.JmsConnectionFactory;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.testutils.TlsServer;
import io.github.fortunen.kete.utils.Amqp1Utils;
import jakarta.jms.JMSException;

public class createConnectionFactoryTests {

	private static final String URL = "amqp://broker.example:5672";
	private static final String TLS_URL = "amqps://broker.example:5671";
	private static final int PROTOCOL_HEADER_LENGTH = 8;

	private static TlsMaterial tlsDisabled() {
		return TlsMaterial.builder().build();
	}

	private static TlsMaterial createTls(boolean verifyHostname) {

		var tls = mock(TlsMaterial.class);
		when(tls.isEnabled()).thenReturn(true);
		when(tls.isVerifyHostname()).thenReturn(verifyHostname);
		when(tls.getKeyStoreAndTrustStoreSSLContext()).thenReturn(mock(SSLContext.class));

		return tls;
	}

	@Test
	public void shouldConnectToTheUrlWithTheCredentials() {

		// act

		var connectionFactory = Amqp1Utils.createConnectionFactory(URL, "alice", "secret", tlsDisabled());

		// assert

		assertThat(connectionFactory.getRemoteURI()).isEqualTo(URL);
		assertThat(connectionFactory.getUsername()).isEqualTo("alice");
		assertThat(connectionFactory.getPassword()).isEqualTo("secret");
	}

	@Test
	public void shouldKeepTheValuesOfTheClientForWhatIsNotConfigured() {

		for (var blank : new String[] { null, "", " \t" }) {

			// arrange

			var untouched = new JmsConnectionFactory(URL);

			// act

			var connectionFactory = Amqp1Utils.createConnectionFactory(URL, blank, blank, tlsDisabled());

			// assert

			assertThat(connectionFactory.getProperties()).isEqualTo(untouched.getProperties());
			assertThat(connectionFactory.getUsername()).isNull();
			assertThat(connectionFactory.getPassword()).isNull();
		}
	}

	@Test
	public void shouldPassOnCredentialsUnchanged() {

		// arrange

		var hostile = " \u00DF\u0130\uD83D\uDE00\"'\\%2F:@/?&=${realm}\n";

		// act

		var connectionFactory = Amqp1Utils.createConnectionFactory(URL, "u" + hostile, "p" + hostile, tlsDisabled());

		// assert

		assertThat(connectionFactory.getUsername()).isEqualTo("u" + hostile);
		assertThat(connectionFactory.getPassword()).isEqualTo("p" + hostile);
		assertThat(connectionFactory.getRemoteURI()).isEqualTo(URL);
	}

	@Test
	public void shouldApplyTheTimeoutsOfTheUrl() {

		// arrange

		var url = Amqp1Utils.createUrl("amqp", "broker.example", 5672, 90, 15);

		// act

		var connectionFactory = Amqp1Utils.createConnectionFactory(url, null, null, tlsDisabled());

		// assert

		assertThat(connectionFactory.getSendTimeout()).isEqualTo(15_000);
		assertThat(connectionFactory.getRemoteURI()).isEqualTo(URL + "?amqp.idleTimeout=90000");
	}

	@Test
	public void shouldTellTheClientWhetherToVerifyTheHostname() {

		// act

		var verifying = Amqp1Utils.createConnectionFactory(TLS_URL, null, null, createTls(true));
		var trusting = Amqp1Utils.createConnectionFactory(TLS_URL, null, null, createTls(false));

		// assert

		assertThat(verifying.getRemoteURI()).isEqualTo(TLS_URL + "?transport.verifyHost=true");
		assertThat(trusting.getRemoteURI()).isEqualTo(TLS_URL + "?transport.verifyHost=false");
	}

	@Test
	public void shouldUseTheCredentialsWithTls() {

		// act

		var connectionFactory = Amqp1Utils.createConnectionFactory(TLS_URL, "alice", "secret", createTls(true));

		// assert

		assertThat(connectionFactory.getRemoteURI()).isEqualTo(TLS_URL + "?transport.verifyHost=true");
		assertThat(connectionFactory.getUsername()).isEqualTo("alice");
		assertThat(connectionFactory.getPassword()).isEqualTo("secret");
	}

	@Test
	public void shouldKeepTheTimeoutsOfTheUrlWithTls() {

		// arrange

		var url = Amqp1Utils.createUrl("amqps", "broker.example", 5671, 90, 15);

		// act

		var connectionFactory = Amqp1Utils.createConnectionFactory(url, null, null, createTls(false));

		// assert

		assertThat(connectionFactory.getSendTimeout()).isEqualTo(15_000);
		assertThat(URI.create(connectionFactory.getRemoteURI())).hasAuthority("broker.example:5671").hasParameter("amqp.idleTimeout", "90000").hasParameter("transport.verifyHost", "false");
	}

	@Test
	public void shouldAcceptTheCertificateOfAnotherHostUnlessTheHostnameIsVerified() throws Exception {

		// arrange

		var tls = TlsServer.createTls("another.example");

		try (var server = new TlsServer(tls, PROTOCOL_HEADER_LENGTH)) {

			var url = Amqp1Utils.createUrl("amqps", server.getHost(), server.getPort(), null, null);
			var connectionFactory = Amqp1Utils.createConnectionFactory(url, "alice", "secret", tls);

			// act - the server hangs up after the protocol header

			var thrown = catchThrowable(connectionFactory::createConnection);

			// assert

			assertThat(thrown).isInstanceOf(JMSException.class);
			assertThat(new String(server.getFirstBytes(), StandardCharsets.ISO_8859_1)).startsWith("AMQP");
		}
	}

	@Test
	public void shouldRefuseTheCertificateOfAnotherHostWhenTheHostnameIsVerified() throws Exception {

		// arrange

		var tls = TlsServer.createTls("another.example");
		tls.setVerifyHostname(true);

		try (var server = new TlsServer(tls, PROTOCOL_HEADER_LENGTH)) {

			var url = Amqp1Utils.createUrl("amqps", server.getHost(), server.getPort(), null, null);
			var connectionFactory = Amqp1Utils.createConnectionFactory(url, "alice", "secret", tls);

			// act

			var thrown = catchThrowable(connectionFactory::createConnection);

			// assert

			assertThat(thrown).isInstanceOf(JMSException.class).hasStackTraceContaining(SSLHandshakeException.class.getName());
			assertThat(server.getFirstBytes()).isEmpty();
		}
	}

	@Test
	public void shouldThrowWhenUrlMissing() {

		for (var url : new String[] { null, "", "  " }) {

			// act

			var thrown = catchThrowable(() -> Amqp1Utils.createConnectionFactory(url, "alice", "secret", tlsDisabled()));

			// assert

			assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("url is required");
		}
	}

	@Test
	public void shouldThrowWhenTlsNull() {

		// act

		var thrown = catchThrowable(() -> Amqp1Utils.createConnectionFactory(URL, "alice", "secret", null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("tls is required");
	}

	@Test
	public void shouldNameTheUrlThatTheClientCannotRead() {

		// arrange

		var url = Amqp1Utils.createUrl("amqp", "broker example", 5672, null, null);

		// act

		var thrown = catchThrowable(() -> Amqp1Utils.createConnectionFactory(url, null, null, tlsDisabled()));

		// assert

		assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("amqp://broker example:5672");
	}
}
