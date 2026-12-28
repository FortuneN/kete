package io.github.fortunen.kete.unittests.utils.natsutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.net.URI;
import java.time.Duration;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.utils.NatsUtils;

public class createOptionsBuilderValidationTests {

	private static final String[] SERVERS = { "nats://b.example:4223", "nats://a.example:4222" };

	private static TlsMaterial tlsDisabled() {
		return TlsMaterial.builder().build();
	}

	@Test
	public void shouldUseEveryServer() {

		// act

		var options = NatsUtils.createOptionsBuilder(SERVERS, 5, 30, "kete é", tlsDisabled()).build();

		// assert

		assertThat(options.getServers()).containsExactly(URI.create("nats://b.example:4223"), URI.create("nats://a.example:4222"));
		assertThat(options.getConnectionName()).isEqualTo("kete é");
	}

	@Test
	public void shouldAcceptTimesOfZero() {

		// act

		var options = NatsUtils.createOptionsBuilder(SERVERS, 0, 0, "kete", tlsDisabled()).build();

		// assert

		assertThat(options.getConnectionTimeout()).isEqualTo(Duration.ZERO);
		assertThat(options.getPingInterval()).isEqualTo(Duration.ZERO);
	}

	@Test
	public void shouldNotLookAtTheStoresWithoutTls() {

		// arrange

		var tls = mock(TlsMaterial.class);

		// act

		var options = NatsUtils.createOptionsBuilder(SERVERS, 5, 30, "kete", tls).build();

		// assert

		assertThat(options.getSslContext()).isNull();
		verify(tls, never()).getHostnameVerifyingSSLContext();
		verify(tls, never()).getKeyStoreAndTrustStoreSSLContext();
	}

	@Test
	public void shouldThrowWhenServersNull() {

		// act

		var thrown = catchThrowable(() -> NatsUtils.createOptionsBuilder(null, 5, 30, "kete", tlsDisabled()));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("servers is required");
	}

	@Test
	public void shouldThrowWhenATimeIsNegative() {

		for (var negative : new int[] { -1, Integer.MIN_VALUE }) {

			// act

			var connectionTimeout = catchThrowable(() -> NatsUtils.createOptionsBuilder(SERVERS, negative, 30, "kete", tlsDisabled()));
			var pingInterval = catchThrowable(() -> NatsUtils.createOptionsBuilder(SERVERS, 5, negative, "kete", tlsDisabled()));

			// assert

			assertThat(connectionTimeout).isInstanceOf(IllegalStateException.class).hasMessage("connectionTimeoutSeconds must be non-negative");
			assertThat(pingInterval).isInstanceOf(IllegalStateException.class).hasMessage("pingIntervalSeconds must be non-negative");
		}
	}

	@Test
	public void shouldThrowWhenConnectionNameNullOrBlank() {

		for (var blank : new String[] { null, " \t" }) {

			// act

			var thrown = catchThrowable(() -> NatsUtils.createOptionsBuilder(SERVERS, 5, 30, blank, tlsDisabled()));

			// assert

			assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("connectionName is required");
		}
	}

	@Test
	public void shouldThrowWhenTlsNull() {

		// act

		var thrown = catchThrowable(() -> NatsUtils.createOptionsBuilder(SERVERS, 5, 30, "kete", null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("tls is required");
	}
}
