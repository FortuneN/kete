package io.github.fortunen.kete.unittests.utils.kafkautils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.security.ssl.DefaultSslEngineFactory;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.utils.KafkaUtils;

public class applyTlsTests {

	private static Properties withSecurityProtocol(Object securityProtocol) {

		var producerConfiguration = new Properties();
		producerConfiguration.put("security.protocol", securityProtocol);

		return producerConfiguration;
	}

	private static TlsMaterial createCompleteTls() {

		var tls = mock(TlsMaterial.class);
		when(tls.isEnabled()).thenReturn(true);
		when(tls.getVersion()).thenReturn("TLSv1.3");
		when(tls.getTrustStoreType()).thenReturn("PKCS12");
		when(tls.getTrustStoreFilePath()).thenReturn("C:\\stores\\trust é.p12");
		when(tls.getTrustStorePassword()).thenReturn("trust \"secret\"");
		when(tls.getTrustManagerAlgorithm()).thenReturn("PKIX");
		when(tls.getKeyStoreType()).thenReturn("JKS");
		when(tls.getKeyStoreFilePath()).thenReturn("/stores/key.jks");
		when(tls.getKeyStorePassword()).thenReturn("store secret");
		when(tls.getKeyPassword()).thenReturn("key secret");
		when(tls.getKeyManagerAlgorithm()).thenReturn("SunX509");

		return tls;
	}

	private static Map<String, Object> createExpectedTrustSettings() {

		var expected = new HashMap<String, Object>();
		expected.put("security.protocol", "SSL");
		expected.put("ssl.protocol", "TLSv1.3");
		expected.put("ssl.truststore.type", "PKCS12");
		expected.put("ssl.truststore.location", "C:\\stores\\trust é.p12");
		expected.put("ssl.truststore.password", "trust \"secret\"");
		expected.put("ssl.trustmanager.algorithm", "PKIX");

		return expected;
	}

	@Test
	public void shouldConfigureOnlyTheTrustStoreWithoutAKeyStoreOfTheUser() {

		// arrange

		var producerConfiguration = withSecurityProtocol("SSL");

		// act

		KafkaUtils.applyTls(producerConfiguration, createCompleteTls());

		// assert

		assertThat(producerConfiguration).isEqualTo(createExpectedTrustSettings());
	}

	@Test
	public void shouldConfigureTheKeyStoreOfTheUserForMutualTls() {

		// arrange

		var tls = createCompleteTls();
		when(tls.isKeyStoreConfigured()).thenReturn(true);
		var producerConfiguration = withSecurityProtocol("SSL");
		var expected = createExpectedTrustSettings();
		expected.put("ssl.keystore.type", "JKS");
		expected.put("ssl.keystore.location", "/stores/key.jks");
		expected.put("ssl.keystore.password", "store secret");
		expected.put("ssl.key.password", "key secret");
		expected.put("ssl.keymanager.algorithm", "SunX509");

		// act

		KafkaUtils.applyTls(producerConfiguration, tls);

		// assert

		assertThat(producerConfiguration).isEqualTo(expected);
	}

	// an empty password is no password for Kafka: without the setting it opens the store without one

	@Test
	public void shouldLeaveOutWhatIsNotSet() {

		for (var missing : new String[] { null, "", " " }) {

			// arrange

			var tls = mock(TlsMaterial.class);
			when(tls.isEnabled()).thenReturn(true);
			when(tls.isKeyStoreConfigured()).thenReturn(true);
			when(tls.getVersion()).thenReturn(missing);
			when(tls.getTrustStoreType()).thenReturn(missing);
			when(tls.getTrustStoreFilePath()).thenReturn("/stores/trust.jks");
			when(tls.getTrustStorePassword()).thenReturn(missing);
			when(tls.getTrustManagerAlgorithm()).thenReturn(missing);
			when(tls.getKeyStoreType()).thenReturn(missing);
			when(tls.getKeyStoreFilePath()).thenReturn("/stores/key.jks");
			when(tls.getKeyStorePassword()).thenReturn(missing);
			when(tls.getKeyPassword()).thenReturn(missing);
			when(tls.getKeyManagerAlgorithm()).thenReturn(missing);
			var producerConfiguration = withSecurityProtocol("SASL_SSL");

			// act

			KafkaUtils.applyTls(producerConfiguration, tls);

			// assert

			assertThat(producerConfiguration).isEqualTo(Map.of(
				"security.protocol", "SASL_SSL",
				"ssl.truststore.location", "/stores/trust.jks",
				"ssl.keystore.location", "/stores/key.jks"
			));
		}
	}

	@Test
	public void shouldDemandTheHostnameCheckOnlyWhenAsked() {

		// arrange

		var verifying = createCompleteTls();
		when(verifying.isVerifyHostname()).thenReturn(true);
		var switchedOffByUser = withSecurityProtocol("SSL");
		switchedOffByUser.put("ssl.endpoint.identification.algorithm", "");
		var switchedOffButAskedFor = withSecurityProtocol("SSL");
		switchedOffButAskedFor.put("ssl.endpoint.identification.algorithm", "");

		// act

		KafkaUtils.applyTls(switchedOffByUser, createCompleteTls());
		KafkaUtils.applyTls(switchedOffButAskedFor, verifying);

		// assert

		assertThat(switchedOffByUser).containsEntry("ssl.endpoint.identification.algorithm", "");
		assertThat(switchedOffButAskedFor).containsEntry("ssl.endpoint.identification.algorithm", "https");
	}

	@Test
	public void shouldWriteStoresThatKafkaCanOpen() throws Exception {

		// arrange

		var tls = TlsMaterial.builder()
			.withEnabled(true)
			.withServerHostNames(new String[] { "localhost" })
			.withTrustStorePassword("trust secret")
			.withKeyStorePassword("key secret")
			.withKeyPassword("key secret")
			.build();
		tls.setKeyStoreConfigured(true);
		var producerConfiguration = withSecurityProtocol("SSL");
		producerConfiguration.put("bootstrap.servers", "127.0.0.1:9092");

		// act

		KafkaUtils.applyDefaults(producerConfiguration);
		KafkaUtils.applyTls(producerConfiguration, tls);

		// assert

		try (var engineFactory = new DefaultSslEngineFactory()) {
			engineFactory.configure(new ProducerConfig(producerConfiguration).values());
			assertThat(engineFactory.truststore().getCertificate("ca-certificate")).isNotNull().isEqualTo(tls.getTrustStore().getCertificate("ca-certificate"));
			assertThat(engineFactory.keystore().getCertificate("client-key")).isNotNull().isEqualTo(tls.getKeyStore().getCertificate("client-key"));
		}
	}

	// Kafka removes the spaces itself

	@Test
	public void shouldAcceptASecurityProtocolWithSpacesAround() {

		// arrange

		var producerConfiguration = withSecurityProtocol(" SASL_SSL\t");
		producerConfiguration.put("bootstrap.servers", "127.0.0.1:9092");
		KafkaUtils.applyDefaults(producerConfiguration);

		// act

		KafkaUtils.applyTls(producerConfiguration, createCompleteTls());

		// assert

		assertThat(new ProducerConfig(producerConfiguration).getString("security.protocol")).isEqualTo("SASL_SSL");
	}

	@Test
	public void shouldChangeNothingWithoutTls() {

		// arrange

		var tls = createCompleteTls();
		when(tls.isEnabled()).thenReturn(false);
		when(tls.isVerifyHostname()).thenReturn(true);
		when(tls.isKeyStoreConfigured()).thenReturn(true);
		var producerConfiguration = withSecurityProtocol("PLAINTEXT");
		var withoutSecurityProtocol = new Properties();

		// act

		KafkaUtils.applyTls(producerConfiguration, tls);
		KafkaUtils.applyTls(withoutSecurityProtocol, tls);

		// assert

		assertThat(producerConfiguration).isEqualTo(Map.of("security.protocol", "PLAINTEXT"));
		assertThat(withoutSecurityProtocol).isEmpty();
	}

	// Kafka would connect without TLS and never look at the stores

	@Test
	public void shouldRefuseASecurityProtocolWithoutTls() {

		for (var securityProtocol : new String[] { "PLAINTEXT", "SASL_PLAINTEXT", "ssl", "SSL,SASL_SSL", "é" }) {

			// act

			var thrown = catchThrowable(() -> KafkaUtils.applyTls(withSecurityProtocol(securityProtocol), createCompleteTls()));

			// assert

			assertThat(thrown).as(securityProtocol).isInstanceOf(IllegalStateException.class).hasMessage(".destination.security.protocol must be 'SSL' or 'SASL_SSL' when TLS is enabled");
		}
	}

	@Test
	public void shouldRequireASecurityProtocol() {

		for (var producerConfiguration : new Properties[] { new Properties(), withSecurityProtocol(""), withSecurityProtocol(" \t"), withSecurityProtocol(1) }) {

			// act

			var thrown = catchThrowable(() -> KafkaUtils.applyTls(producerConfiguration, createCompleteTls()));

			// assert

			assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage(".destination.security.protocol is required");
		}
	}

	@Test
	public void shouldThrowWhenProducerConfigurationNull() {

		// act

		var thrown = catchThrowable(() -> KafkaUtils.applyTls(null, createCompleteTls()));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("producerConfiguration is required");
	}

	@Test
	public void shouldThrowWhenTlsNull() {

		// act

		var thrown = catchThrowable(() -> KafkaUtils.applyTls(withSecurityProtocol("SSL"), null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("tls is required");
	}
}
