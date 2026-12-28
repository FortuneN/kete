package io.github.fortunen.kete.unittests.utils.mqtt3utils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocketFactory;

import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.utils.Mqtt3Utils;
import io.github.fortunen.kete.utils.MqttUtils;

public class createConnectOptionsTests {

	private static TlsMaterial tlsDisabled() {
		return TlsMaterial.builder().build();
	}

	private static MqttUtils.Settings createSettings(String username, String password) {
		return createSettings(true, false, 60, false, username, password);
	}

	private static MqttUtils.Settings createSettings(boolean cleanSession, boolean hasCleanSession, int keepAliveIntervalSeconds, boolean hasKeepAliveInterval, String username, String password) {
		return new MqttUtils.Settings("broker.example", "tcp", "tcp://", 1883, "tcp://broker.example:1883", "events", 1, false, "kete", cleanSession, hasCleanSession, 7, keepAliveIntervalSeconds, hasKeepAliveInterval, 55, username, password);
	}

	@Test
	public void shouldUseEverySetting() {

		// act

		var options = Mqtt3Utils.createConnectOptions(createSettings(false, true, 15, true, "alice", "secret"), tlsDisabled());

		// assert

		assertThat(options.getMaxInflight()).isEqualTo(55);
		assertThat(options.getConnectionTimeout()).isEqualTo(7);
		assertThat(options.isAutomaticReconnect()).isTrue();
		assertThat(options.isCleanSession()).isFalse();
		assertThat(options.getKeepAliveInterval()).isEqualTo(15);
		assertThat(options.getUserName()).isEqualTo("alice");
		assertThat(options.getPassword()).containsExactly('s', 'e', 'c', 'r', 'e', 't');
	}

	// the settings then hold values as well, but nobody has asked for them

	@Test
	public void shouldKeepTheValuesOfTheClientForWhatIsNotConfigured() {

		// arrange

		var untouched = new MqttConnectOptions();

		// act

		var options = Mqtt3Utils.createConnectOptions(createSettings(!untouched.isCleanSession(), false, 15, false, "", ""), tlsDisabled());

		// assert

		assertThat(options.isCleanSession()).isEqualTo(untouched.isCleanSession());
		assertThat(options.getKeepAliveInterval()).isEqualTo(untouched.getKeepAliveInterval());
		assertThat(options.getUserName()).isEqualTo(untouched.getUserName());
		assertThat(options.getPassword()).isEqualTo(untouched.getPassword());
		assertThat(options.getSocketFactory()).isEqualTo(untouched.getSocketFactory());
		assertThat(options.isHttpsHostnameVerificationEnabled()).isEqualTo(untouched.isHttpsHostnameVerificationEnabled());
		assertThat(options.getMqttVersion()).isEqualTo(untouched.getMqttVersion());
		assertThat(options.getWillMessage()).isEqualTo(untouched.getWillMessage());
		assertThat(options.getServerURIs()).isEqualTo(untouched.getServerURIs());
	}

	@Test
	public void shouldStartWithACleanSessionWhenConfigured() {

		// act

		var options = Mqtt3Utils.createConnectOptions(createSettings(true, true, 60, false, "", ""), tlsDisabled());

		// assert

		assertThat(options.isCleanSession()).isTrue();
	}

	@Test
	public void shouldSwitchTheKeepAliveOffWithZero() {

		// act

		var options = Mqtt3Utils.createConnectOptions(createSettings(true, false, 0, true, "", ""), tlsDisabled());

		// assert

		assertThat(options.getKeepAliveInterval()).isZero();
	}

	@Test
	public void shouldLogInAnonymouslyWithoutCredentials() {

		for (var blank : new String[] { null, "", " \t" }) {

			// act

			var options = Mqtt3Utils.createConnectOptions(createSettings(blank, blank), tlsDisabled());

			// assert

			assertThat(options.getUserName()).isNull();
			assertThat(options.getPassword()).isNull();
		}
	}

	@Test
	public void shouldPassOnCredentialsUnchanged() {

		// arrange

		var hostile = " \u00DF\u0130\uD83D\uDE00\"'\\%2F:@/${realm}\n";

		// act

		var options = Mqtt3Utils.createConnectOptions(createSettings("u" + hostile, "p" + hostile), tlsDisabled());

		// assert

		assertThat(options.getUserName()).isEqualTo("u" + hostile);
		assertThat(new String(options.getPassword())).isEqualTo("p" + hostile);
	}

	@Test
	public void shouldUseTheTlsMaterialAndFollowTheWishToVerifyTheHostname() {

		for (var verifyHostname : new boolean[] { true, false }) {

			// arrange

			var tls = mock(TlsMaterial.class);
			var sslContext = mock(SSLContext.class);
			var socketFactory = mock(SSLSocketFactory.class);
			when(tls.isEnabled()).thenReturn(true);
			when(tls.isVerifyHostname()).thenReturn(verifyHostname);
			when(sslContext.getSocketFactory()).thenReturn(socketFactory);
			when(tls.getKeyStoreAndTrustStoreSSLContext()).thenReturn(sslContext);

			// act

			var options = Mqtt3Utils.createConnectOptions(createSettings("", ""), tls);

			// assert

			assertThat(options.getSocketFactory()).isSameAs(socketFactory);
			assertThat(options.isHttpsHostnameVerificationEnabled()).isEqualTo(verifyHostname);
		}
	}

	@Test
	public void shouldNotTouchTheTlsMaterialWhenTlsIsDisabled() {

		// arrange

		var tls = mock(TlsMaterial.class);

		// act

		var options = Mqtt3Utils.createConnectOptions(createSettings("", ""), tls);

		// assert

		assertThat(options.getSocketFactory()).isNull();
		verify(tls, never()).getKeyStoreAndTrustStoreSSLContext();
	}

	@Test
	public void shouldThrowWhenSettingsNull() {

		// act

		var thrown = catchThrowable(() -> Mqtt3Utils.createConnectOptions(null, tlsDisabled()));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("settings is required");
	}

	@Test
	public void shouldThrowWhenTlsNull() {

		// act

		var thrown = catchThrowable(() -> Mqtt3Utils.createConnectOptions(createSettings("", ""), null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("tls is required");
	}
}
