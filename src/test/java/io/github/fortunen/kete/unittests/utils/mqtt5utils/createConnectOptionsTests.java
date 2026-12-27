package io.github.fortunen.kete.unittests.utils.mqtt5utils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocketFactory;

import org.eclipse.paho.mqttv5.client.MqttConnectionOptions;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.utils.Mqtt5Utils;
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

		var options = Mqtt5Utils.createConnectOptions(createSettings(false, true, 15, true, "alice", "secret"), tlsDisabled());

		// assert

		assertThat(options.getReceiveMaximum()).isEqualTo(55);
		assertThat(options.getConnectionTimeout()).isEqualTo(7);
		assertThat(options.isAutomaticReconnect()).isTrue();
		assertThat(options.isCleanStart()).isFalse();
		assertThat(options.getKeepAliveInterval()).isEqualTo(15);
		assertThat(options.getUserName()).isEqualTo("alice");
		assertThat(options.getPassword()).isEqualTo("secret".getBytes(StandardCharsets.UTF_8));
	}

	// the settings then hold values as well, but nobody has asked for them

	@Test
	public void shouldKeepTheValuesOfTheClientForWhatIsNotConfigured() {

		// arrange

		var untouched = new MqttConnectionOptions();

		// act

		var options = Mqtt5Utils.createConnectOptions(createSettings(!untouched.isCleanStart(), false, 15, false, "", ""), tlsDisabled());

		// assert

		assertThat(options.isCleanStart()).isEqualTo(untouched.isCleanStart());
		assertThat(options.getKeepAliveInterval()).isEqualTo(untouched.getKeepAliveInterval());
		assertThat(options.getUserName()).isEqualTo(untouched.getUserName());
		assertThat(options.getPassword()).isEqualTo(untouched.getPassword());
		assertThat(options.getSocketFactory()).isEqualTo(untouched.getSocketFactory());
		assertThat(options.isHttpsHostnameVerificationEnabled()).isEqualTo(untouched.isHttpsHostnameVerificationEnabled());
		assertThat(options.getMqttVersion()).isEqualTo(untouched.getMqttVersion());
		assertThat(options.getWillMessage()).isEqualTo(untouched.getWillMessage());
		assertThat(options.getServerURIs()).isEqualTo(untouched.getServerURIs());
		assertThat(options.getSessionExpiryInterval()).isEqualTo(untouched.getSessionExpiryInterval());
		assertThat(options.getMaximumPacketSize()).isEqualTo(untouched.getMaximumPacketSize());
		assertThat(options.getTopicAliasMaximum()).isEqualTo(untouched.getTopicAliasMaximum());
		assertThat(options.getUserProperties()).isEqualTo(untouched.getUserProperties());
	}

	@Test
	public void shouldStartCleanWhenConfigured() {

		// act

		var options = Mqtt5Utils.createConnectOptions(createSettings(true, true, 60, false, "", ""), tlsDisabled());

		// assert

		assertThat(options.isCleanStart()).isTrue();
	}

	// MQTT 5 allows 1 to 65535

	@Test
	public void shouldUseTheLowestAndTheHighestReceiveMaximum() {

		for (var maxInflight : new int[] { 1, 65535 }) {

			// arrange

			var settings = new MqttUtils.Settings("broker.example", "tcp", "tcp://", 1883, "tcp://broker.example:1883", "events", 1, false, "kete", true, false, 7, 60, false, maxInflight, "", "");

			// act

			var options = Mqtt5Utils.createConnectOptions(settings, tlsDisabled());

			// assert

			assertThat(options.getReceiveMaximum()).isEqualTo(maxInflight);
		}
	}

	@Test
	public void shouldSwitchTheKeepAliveOffWithZero() {

		// act

		var options = Mqtt5Utils.createConnectOptions(createSettings(true, false, 0, true, "", ""), tlsDisabled());

		// assert

		assertThat(options.getKeepAliveInterval()).isZero();
	}

	@Test
	public void shouldLogInAnonymouslyWithoutCredentials() {

		for (var blank : new String[] { null, "", " \t" }) {

			// act

			var options = Mqtt5Utils.createConnectOptions(createSettings(blank, blank), tlsDisabled());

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

		var options = Mqtt5Utils.createConnectOptions(createSettings("u" + hostile, "p" + hostile), tlsDisabled());

		// assert

		assertThat(options.getUserName()).isEqualTo("u" + hostile);
		assertThat(options.getPassword()).isEqualTo(("p" + hostile).getBytes(StandardCharsets.UTF_8));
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

			var options = Mqtt5Utils.createConnectOptions(createSettings("", ""), tls);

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

		var options = Mqtt5Utils.createConnectOptions(createSettings("", ""), tls);

		// assert

		assertThat(options.getSocketFactory()).isNull();
		verify(tls, never()).getKeyStoreAndTrustStoreSSLContext();
	}

	@Test
	public void shouldThrowWhenSettingsNull() {

		// act

		var thrown = catchThrowable(() -> Mqtt5Utils.createConnectOptions(null, tlsDisabled()));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("settings is required");
	}

	@Test
	public void shouldThrowWhenTlsNull() {

		// act

		var thrown = catchThrowable(() -> Mqtt5Utils.createConnectOptions(createSettings("", ""), null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("tls is required");
	}
}
