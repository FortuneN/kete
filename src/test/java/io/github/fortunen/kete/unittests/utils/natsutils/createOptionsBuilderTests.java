package io.github.fortunen.kete.unittests.utils.natsutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Duration;

import javax.net.ssl.SSLContext;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.utils.NatsUtils;

public class createOptionsBuilderTests {

	@Test
	public void shouldParseServersTrimmingAndDroppingBlanks() {

		// act

		var servers = NatsUtils.parseServers(" nats://a:4222 , ,nats://b:4222,");

		// assert

		assertThat(servers).containsExactly("nats://a:4222", "nats://b:4222");
	}

	@Test
	public void shouldThrowWhenServersIsBlank() {

		// act

		var thrown = catchThrowable(() -> NatsUtils.parseServers(" "));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("servers is required");
	}

	@Test
	public void shouldBuildOptionsWithTimeoutsNameAndFailFastReconnect() {

		// act

		var options = NatsUtils.createOptionsBuilder(new String[] { "nats://a:4222" }, 5, 30, "kete", TlsMaterial.builder().build()).build();

		// assert

		assertThat(options.getServers()).hasSize(1);
		assertThat(options.getConnectionTimeout()).isEqualTo(Duration.ofSeconds(5));
		assertThat(options.getPingInterval()).isEqualTo(Duration.ofSeconds(30));
		assertThat(options.getConnectionName()).isEqualTo("kete");
		assertThat(options.getMaxReconnect()).isEqualTo(-1);
		assertThat(options.getReconnectBufferSize()).isZero();
		assertThat(options.getSslContext()).isNull();
	}

	@Test
	public void shouldLeaveHostnameVerificationToTheTlsSetting() {

		// arrange

		var servers = new String[] { "nats://a:4222" };
		var verifying = TlsMaterial.builder().withEnabled(true).build();
		verifying.setVerifyHostname(true);
		var notVerifying = TlsMaterial.builder().withEnabled(true).build();
		notVerifying.setVerifyHostname(false);

		// act

		var verifyingOptions = NatsUtils.createOptionsBuilder(servers, 5, 30, "kete", verifying).build();
		var notVerifyingOptions = NatsUtils.createOptionsBuilder(servers, 5, 30, "kete", notVerifying).build();

		// assert

		assertThat(verifyingOptions.isTlsVerifyHostname()).isTrue();
		assertThat(notVerifyingOptions.isTlsVerifyHostname()).isFalse();
	}

	@Test
	public void shouldNotVerifyHostnameOfTlsServerWhenTlsIsNotConfigured() {

		// arrange

		var servers = new String[] { "tls://a:4222" };
		var tls = TlsMaterial.builder().build();

		// act

		var options = NatsUtils.createOptionsBuilder(servers, 5, 30, "kete", tls).build();

		// assert

		assertThat(options.getSslContext()).isNotNull();
		assertThat(options.isTlsVerifyHostname()).isFalse();
	}

	@Test
	public void shouldThrowWhenConnectionNameIsBlank() {

		// act

		var thrown = catchThrowable(() -> NatsUtils.createOptionsBuilder(new String[] { "nats://a:4222" }, 5, 30, "", TlsMaterial.builder().build()));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("connectionName is required");
	}

	@Test
	public void shouldVerifyTheHostnameOnlyWhenAsked() throws Exception {

		// arrange

		var trusting = mock(TlsMaterial.class);
		var trustingContext = SSLContext.getInstance("TLS");
		when(trusting.isEnabled()).thenReturn(true);
		when(trusting.getKeyStoreAndTrustStoreSSLContext()).thenReturn(trustingContext);

		var verifying = mock(TlsMaterial.class);
		var hostnameVerifyingContext = SSLContext.getInstance("TLS");
		when(verifying.isEnabled()).thenReturn(true);
		when(verifying.isVerifyHostname()).thenReturn(true);
		when(verifying.getHostnameVerifyingSSLContext()).thenReturn(hostnameVerifyingContext);

		// act

		var withoutVerification = NatsUtils.createOptionsBuilder(new String[] { "tls://a:4222" }, 5, 30, "kete", trusting).build();
		var withVerification = NatsUtils.createOptionsBuilder(new String[] { "tls://a:4222" }, 5, 30, "kete", verifying).build();

		// assert

		assertThat(withoutVerification.getSslContext()).isSameAs(trustingContext);
		assertThat(withVerification.getSslContext()).isSameAs(hostnameVerifyingContext);
	}

	// the client counts in int milliseconds

	@Test
	public void shouldNotOverflowWithTheLongestConnectionTimeout() {

		// act

		var options = NatsUtils.createOptionsBuilder(new String[] { "nats://a:4222" }, Integer.MAX_VALUE, 30, "kete", TlsMaterial.builder().build()).build();

		// assert

		assertThat(options.getConnectionTimeout()).isEqualTo(Duration.ofMillis(Integer.MAX_VALUE));
	}
}
