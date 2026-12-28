package io.github.fortunen.kete.unittests.utils.amqp091utils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLHandshakeException;
import javax.net.ssl.SSLSocketFactory;

import org.junit.jupiter.api.Test;

import com.rabbitmq.client.ConnectionFactory;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.testutils.TlsServer;
import io.github.fortunen.kete.utils.Amqp091Utils;

public class createConnectionFactoryTests {

	private static final String PROTOCOL_HEADER = "AMQP\0\0\11\1";

	private static TlsMaterial tlsDisabled() {
		return TlsMaterial.builder().build();
	}

	private static Amqp091Utils.Settings createMinimalSettings(String host, int port) {
		return new Amqp091Utils.Settings(host, port, null, null, null, 30, 5, 5, null, null, null, null);
	}

	private static Amqp091Utils.Settings createSettings(String username, String password, String virtualHost) {
		return new Amqp091Utils.Settings("broker.example", 5672, username, password, virtualHost, 30, 10, 10, null, null, null, null);
	}

	private static Amqp091Utils.Settings createSettings(boolean automaticRecoveryEnabled, boolean topologyRecoveryEnabled) {
		return new Amqp091Utils.Settings("broker.example", 5672, null, null, null, 30, 10, 10, null, automaticRecoveryEnabled, topologyRecoveryEnabled, null);
	}

	@Test
	public void shouldUseEverySetting() {

		// arrange

		var settings = new Amqp091Utils.Settings("broker.example", 5673, "alice", "secret", "events", 21, 22, 23, 24, false, false, 25);

		// act

		var connectionFactory = Amqp091Utils.createConnectionFactory(settings, tlsDisabled());

		// assert

		assertThat(connectionFactory.getHost()).isEqualTo("broker.example");
		assertThat(connectionFactory.getPort()).isEqualTo(5673);
		assertThat(connectionFactory.getUsername()).isEqualTo("alice");
		assertThat(connectionFactory.getPassword()).isEqualTo("secret");
		assertThat(connectionFactory.getVirtualHost()).isEqualTo("events");
		assertThat(connectionFactory.getRequestedHeartbeat()).isEqualTo(21);
		assertThat(connectionFactory.getConnectionTimeout()).isEqualTo(22_000);
		assertThat(connectionFactory.getChannelRpcTimeout()).isEqualTo(23_000);
		assertThat(connectionFactory.getHandshakeTimeout()).isEqualTo(24_000);
		assertThat(connectionFactory.isAutomaticRecoveryEnabled()).isFalse();
		assertThat(connectionFactory.isTopologyRecoveryEnabled()).isFalse();
		assertThat(connectionFactory.getNetworkRecoveryInterval()).isEqualTo(25_000);
		assertThat(connectionFactory.isSSL()).isFalse();
	}

	@Test
	public void shouldKeepTheValuesOfTheClientForWhatIsNotConfigured() {

		// arrange

		var untouched = new ConnectionFactory();

		// act

		var connectionFactory = Amqp091Utils.createConnectionFactory(createMinimalSettings("broker.example", 5672), tlsDisabled());

		// assert

		assertThat(connectionFactory.getUsername()).isEqualTo(untouched.getUsername());
		assertThat(connectionFactory.getPassword()).isEqualTo(untouched.getPassword());
		assertThat(connectionFactory.getVirtualHost()).isEqualTo(untouched.getVirtualHost());
		assertThat(connectionFactory.getHandshakeTimeout()).isEqualTo(untouched.getHandshakeTimeout());
		assertThat(connectionFactory.isAutomaticRecoveryEnabled()).isEqualTo(untouched.isAutomaticRecoveryEnabled());
		assertThat(connectionFactory.isTopologyRecoveryEnabled()).isEqualTo(untouched.isTopologyRecoveryEnabled());
		assertThat(connectionFactory.getNetworkRecoveryInterval()).isEqualTo(untouched.getNetworkRecoveryInterval());
		assertThat(connectionFactory.getSocketFactory()).isSameAs(untouched.getSocketFactory());
	}

	@Test
	public void shouldTreatBlankCredentialsAndVirtualHostAsNotConfigured() {

		for (var blank : new String[] { "", " ", "\t\n" }) {

			// arrange

			var untouched = new ConnectionFactory();

			// act

			var connectionFactory = Amqp091Utils.createConnectionFactory(createSettings(blank, blank, blank), tlsDisabled());

			// assert

			assertThat(connectionFactory.getUsername()).isEqualTo(untouched.getUsername());
			assertThat(connectionFactory.getPassword()).isEqualTo(untouched.getPassword());
			assertThat(connectionFactory.getVirtualHost()).isEqualTo(untouched.getVirtualHost());
		}
	}

	@Test
	public void shouldPassOnCredentialsAndVirtualHostUnchanged() {

		// arrange

		var hostile = " \u00DF\u0130\uD83D\uDE00\"'\\%2F:@/${realm}\n";

		// act

		var connectionFactory = Amqp091Utils.createConnectionFactory(createSettings("u" + hostile, "p" + hostile, "v" + hostile), tlsDisabled());

		// assert

		assertThat(connectionFactory.getUsername()).isEqualTo("u" + hostile);
		assertThat(connectionFactory.getPassword()).isEqualTo("p" + hostile);
		assertThat(connectionFactory.getVirtualHost()).isEqualTo("v" + hostile);
	}

	@Test
	public void shouldSwitchEachKindOfRecoverySeparately() {

		// act

		var onlyConnection = Amqp091Utils.createConnectionFactory(createSettings(true, false), tlsDisabled());
		var onlyTopology = Amqp091Utils.createConnectionFactory(createSettings(false, true), tlsDisabled());

		// assert

		assertThat(onlyConnection.isAutomaticRecoveryEnabled()).isTrue();
		assertThat(onlyConnection.isTopologyRecoveryEnabled()).isFalse();
		assertThat(onlyTopology.isAutomaticRecoveryEnabled()).isFalse();
		assertThat(onlyTopology.isTopologyRecoveryEnabled()).isTrue();
	}

	@Test
	public void shouldKeepZeroAsNoLimit() {

		// arrange

		var settings = new Amqp091Utils.Settings("broker.example", 5672, null, null, null, 0, 0, 0, 0, null, null, null);

		// act

		var connectionFactory = Amqp091Utils.createConnectionFactory(settings, tlsDisabled());

		// assert

		assertThat(connectionFactory.getRequestedHeartbeat()).isZero();
		assertThat(connectionFactory.getConnectionTimeout()).isZero();
		assertThat(connectionFactory.getChannelRpcTimeout()).isZero();
		assertThat(connectionFactory.getHandshakeTimeout()).isZero();
	}

	@Test
	public void shouldNotTouchTheTlsMaterialWhenTlsIsDisabled() {

		// arrange

		var tls = mock(TlsMaterial.class);
		when(tls.isVerifyHostname()).thenReturn(true);

		// act

		var connectionFactory = Amqp091Utils.createConnectionFactory(createMinimalSettings("broker.example", 5672), tls);

		// assert

		assertThat(connectionFactory.isSSL()).isFalse();
		verify(tls, never()).getKeyStoreAndTrustStoreSSLContext();
	}

	@Test
	public void shouldOpenSocketsWithTheTlsMaterial() {

		// arrange

		var tls = mock(TlsMaterial.class);
		var sslContext = mock(SSLContext.class);
		var socketFactory = mock(SSLSocketFactory.class);
		when(tls.isEnabled()).thenReturn(true);
		when(sslContext.getSocketFactory()).thenReturn(socketFactory);
		when(tls.getKeyStoreAndTrustStoreSSLContext()).thenReturn(sslContext);

		// act

		var connectionFactory = Amqp091Utils.createConnectionFactory(createMinimalSettings("broker.example", 5671), tls);

		// assert

		assertThat(connectionFactory.isSSL()).isTrue();
		assertThat(connectionFactory.getSocketFactory()).isSameAs(socketFactory);
	}

	@Test
	public void shouldTalkToABrokerWithATrustedCertificate() throws Exception {

		// arrange

		var tls = TlsServer.createTls("127.0.0.1");

		try (var server = new TlsServer(tls, PROTOCOL_HEADER.length())) {

			var connectionFactory = Amqp091Utils.createConnectionFactory(createMinimalSettings(server.getHost(), server.getPort()), tls);

			// act - the server hangs up after the protocol header

			var thrown = catchThrowable(connectionFactory::newConnection);

			// assert

			assertThat(thrown).isInstanceOf(IOException.class);
			assertThat(new String(server.getFirstBytes(), StandardCharsets.ISO_8859_1)).isEqualTo(PROTOCOL_HEADER);
		}
	}

	// the client takes the sockets of its other transport from the SSL context and not from the socket factory

	@Test
	public void shouldUseTheTlsMaterialForNioAsWell() throws Exception {

		// arrange

		var tls = TlsServer.createTls("127.0.0.1");

		try (var server = new TlsServer(tls, PROTOCOL_HEADER.length())) {

			var connectionFactory = Amqp091Utils.createConnectionFactory(createMinimalSettings(server.getHost(), server.getPort()), tls);
			connectionFactory.useNio();

			// act - the server hangs up after the protocol header

			var thrown = catchThrowable(connectionFactory::newConnection);

			// assert

			assertThat(thrown).isInstanceOf(IOException.class);
			assertThat(new String(server.getFirstBytes(), StandardCharsets.ISO_8859_1)).isEqualTo(PROTOCOL_HEADER);
		}
	}

	// the documentation promises this for both values of tls.verify-hostname

	@Test
	public void shouldAlwaysRefuseTheCertificateOfAnotherHost() throws Exception {

		// arrange

		var tls = TlsServer.createTls("another.example");

		for (var verifyHostname : new boolean[] { true, false }) {

			tls.setVerifyHostname(verifyHostname);

			try (var server = new TlsServer(tls, PROTOCOL_HEADER.length())) {

				var connectionFactory = Amqp091Utils.createConnectionFactory(createMinimalSettings(server.getHost(), server.getPort()), tls);

				// act

				var thrown = catchThrowable(connectionFactory::newConnection);

				// assert

				assertThat(thrown).isInstanceOf(SSLHandshakeException.class);
				assertThat(server.getFirstBytes()).isEmpty();
			}
		}
	}

	@Test
	public void shouldPassOnTheWishToVerifyTheHostname() {

		// arrange

		var tls = mock(TlsMaterial.class);
		when(tls.isEnabled()).thenReturn(true);
		when(tls.isVerifyHostname()).thenReturn(true, false);
		when(tls.getKeyStoreAndTrustStoreSSLContext()).thenReturn(mock(SSLContext.class));

		try (var connectionFactories = mockConstruction(ConnectionFactory.class)) {

			// act

			var verifying = Amqp091Utils.createConnectionFactory(createMinimalSettings("broker.example", 5671), tls);
			var standard = Amqp091Utils.createConnectionFactory(createMinimalSettings("broker.example", 5671), tls);

			// assert

			assertThat(connectionFactories.constructed()).containsExactly(verifying, standard);
			verify(verifying).enableHostnameVerification();
			verify(standard, never()).enableHostnameVerification();
		}
	}

	@Test
	public void shouldThrowWhenSettingsNull() {

		// act

		var thrown = catchThrowable(() -> Amqp091Utils.createConnectionFactory(null, tlsDisabled()));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("settings is required");
	}

	@Test
	public void shouldThrowWhenTlsNull() {

		// act

		var thrown = catchThrowable(() -> Amqp091Utils.createConnectionFactory(createMinimalSettings("broker.example", 5672), null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("tls is required");
	}

	@Test
	public void shouldNotOverflowWithTheLongestTimeouts() {

		// arrange

		var settings = new Amqp091Utils.Settings("broker.example", 5672, null, null, null, 30, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, null, null, Integer.MAX_VALUE);

		// act

		var connectionFactory = Amqp091Utils.createConnectionFactory(settings, tlsDisabled());

		// assert

		assertThat(connectionFactory.getConnectionTimeout()).isEqualTo(Integer.MAX_VALUE);
		assertThat(connectionFactory.getChannelRpcTimeout()).isEqualTo(Integer.MAX_VALUE);
		assertThat(connectionFactory.getHandshakeTimeout()).isEqualTo(Integer.MAX_VALUE);
		assertThat(connectionFactory.getNetworkRecoveryInterval()).isEqualTo(Integer.MAX_VALUE);
	}
}
