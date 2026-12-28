package io.github.fortunen.kete.unittests.utils.pulsarutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.apache.pulsar.client.api.AuthenticationFactory;
import org.apache.pulsar.client.api.ClientBuilder;
import org.apache.pulsar.client.api.PulsarClient;
import org.apache.pulsar.client.impl.ClientBuilderImpl;
import org.apache.pulsar.client.impl.conf.ClientConfigurationData;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.utils.PulsarUtils;

public class createClientBuilderTests {

	private static final String SERVICE_URL = "pulsar://a.example:6650,b.example:6650";

	private static TlsMaterial tlsDisabled() {
		return TlsMaterial.builder().build();
	}

	private static TlsMaterial createCompleteTls() {

		var tls = mock(TlsMaterial.class);
		when(tls.isEnabled()).thenReturn(true);
		when(tls.getTrustStoreType()).thenReturn("PKCS12");
		when(tls.getTrustStoreFilePath()).thenReturn("C:\\stores\\trust é.p12");
		when(tls.getTrustStorePassword()).thenReturn("trust \"secret\"");
		when(tls.getKeyStoreType()).thenReturn("BCFKS");
		when(tls.getKeyStoreFilePath()).thenReturn("/stores/key.jks");
		when(tls.getKeyStorePassword()).thenReturn("key secret");

		return tls;
	}

	private static PulsarUtils.ClientSettings withServiceUrl(String serviceUrl) {
		return new PulsarUtils.ClientSettings(serviceUrl, null, null, null, null, null);
	}

	// what the Pulsar client itself would use for this service URL

	private static ClientConfigurationData createLibraryDefaults(String serviceUrl) {
		return configurationOf(PulsarClient.builder().serviceUrl(serviceUrl));
	}

	private static ClientConfigurationData configurationOf(ClientBuilder clientBuilder) {
		return ((ClientBuilderImpl) clientBuilder).getClientConfigurationData();
	}

	@Test
	public void shouldKeepTheValuesOfTheLibraryWhenOnlyTheServiceUrlIsSet() {

		for (var blank : new String[] { null, "", " " }) {

			// act

			var clientBuilder = PulsarUtils.createClientBuilder(new PulsarUtils.ClientSettings(SERVICE_URL, blank, null, null, null, null), tlsDisabled());

			// assert

			assertThat(configurationOf(clientBuilder)).isEqualTo(createLibraryDefaults(SERVICE_URL));
			assertThat(configurationOf(clientBuilder).getServiceUrl()).isEqualTo(SERVICE_URL);
		}
	}

	@Test
	public void shouldUseEverySettingThatIsConfigured() {

		// arrange

		var authentication = AuthenticationFactory.token("secret");
		var settings = new PulsarUtils.ClientSettings(SERVICE_URL, "external", 7, 3, 11, authentication);
		var expected = createLibraryDefaults(SERVICE_URL);
		expected.setListenerName("external");
		expected.setOperationTimeoutMs(7_000);
		expected.setConnectionTimeoutMs(3_000);
		expected.setKeepAliveIntervalSeconds(11);
		expected.setAuthentication(authentication);

		// act

		var clientBuilder = PulsarUtils.createClientBuilder(settings, tlsDisabled());

		// assert

		assertThat(configurationOf(clientBuilder)).isEqualTo(expected);
		assertThat(configurationOf(clientBuilder).getAuthentication()).isSameAs(authentication);
	}

	@Test
	public void shouldTakeZeroAsAValue() {

		// arrange

		var expected = createLibraryDefaults(SERVICE_URL);
		expected.setOperationTimeoutMs(0);
		expected.setConnectionTimeoutMs(0);
		expected.setKeepAliveIntervalSeconds(0);

		// act

		var clientBuilder = PulsarUtils.createClientBuilder(new PulsarUtils.ClientSettings(SERVICE_URL, null, 0, 0, 0, null), tlsDisabled());

		// assert

		assertThat(configurationOf(clientBuilder)).isEqualTo(expected);
	}

	@Test
	public void shouldTrustOnlyTheConfiguredCertificatesWithTls() {

		// arrange

		var expected = createLibraryDefaults("pulsar+ssl://a.example:6651");
		expected.setTlsHostnameVerificationEnable(false);
		expected.setUseKeyStoreTls(true);
		expected.setTlsTrustStoreType("PKCS12");
		expected.setTlsTrustStorePath("C:\\stores\\trust é.p12");
		expected.setTlsTrustStorePassword("trust \"secret\"");

		// act

		var clientBuilder = PulsarUtils.createClientBuilder(withServiceUrl("pulsar+ssl://a.example:6651"), createCompleteTls());

		// assert

		assertThat(configurationOf(clientBuilder)).isEqualTo(expected);
		assertThat(configurationOf(clientBuilder).isUseTls()).isTrue();
		assertThat(configurationOf(clientBuilder).isTlsAllowInsecureConnection()).isFalse();
	}

	@Test
	public void shouldPresentTheCertificateOfTheUserWithMutualTls() {

		// arrange

		var tls = createCompleteTls();
		when(tls.isKeyStoreConfigured()).thenReturn(true);
		when(tls.isVerifyHostname()).thenReturn(true);
		var expected = createLibraryDefaults("pulsar+ssl://a.example:6651");
		expected.setTlsHostnameVerificationEnable(true);
		expected.setUseKeyStoreTls(true);
		expected.setTlsTrustStoreType("PKCS12");
		expected.setTlsTrustStorePath("C:\\stores\\trust é.p12");
		expected.setTlsTrustStorePassword("trust \"secret\"");
		expected.setTlsKeyStoreType("BCFKS");
		expected.setTlsKeyStorePath("/stores/key.jks");
		expected.setTlsKeyStorePassword("key secret");

		// act

		var clientBuilder = PulsarUtils.createClientBuilder(withServiceUrl("pulsar+ssl://a.example:6651"), tls);

		// assert

		assertThat(configurationOf(clientBuilder)).isEqualTo(expected);
	}

	@Test
	public void shouldNotLookAtTheStoresWithoutTls() {

		// arrange

		var tls = createCompleteTls();
		when(tls.isEnabled()).thenReturn(false);
		when(tls.isVerifyHostname()).thenReturn(true);
		when(tls.isKeyStoreConfigured()).thenReturn(true);

		// act

		var clientBuilder = PulsarUtils.createClientBuilder(withServiceUrl(SERVICE_URL), tls);

		// assert

		assertThat(configurationOf(clientBuilder)).isEqualTo(createLibraryDefaults(SERVICE_URL));
	}

	@Test
	public void shouldThrowWhenServiceUrlBlank() {

		for (var blank : new String[] { null, "", " " }) {

			// act

			var thrown = catchThrowable(() -> PulsarUtils.createClientBuilder(withServiceUrl(blank), tlsDisabled()));

			// assert

			assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("serviceUrl");
		}
	}

	@Test
	public void shouldThrowWhenOperationTimeoutNegative() {

		// act

		var thrown = catchThrowable(() -> PulsarUtils.createClientBuilder(new PulsarUtils.ClientSettings(SERVICE_URL, null, -1, null, null, null), tlsDisabled()));

		// assert

		assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("operationTimeout");
	}

	@Test
	public void shouldThrowWhenSettingsNull() {

		// act

		var thrown = catchThrowable(() -> PulsarUtils.createClientBuilder(null, tlsDisabled()));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("settings is required");
	}

	@Test
	public void shouldThrowWhenTlsNull() {

		// act

		var thrown = catchThrowable(() -> PulsarUtils.createClientBuilder(withServiceUrl(SERVICE_URL), null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("tls is required");
	}

	// the client counts in int milliseconds: with an overflow it would never connect

	@Test
	public void shouldNotOverflowWithTheLongestConnectionTimeout() {

		// act

		var clientBuilder = PulsarUtils.createClientBuilder(new PulsarUtils.ClientSettings(SERVICE_URL, null, null, Integer.MAX_VALUE, null, null), tlsDisabled());

		// assert

		assertThat(configurationOf(clientBuilder).getConnectionTimeoutMs()).isEqualTo(Integer.MAX_VALUE);
	}
}
