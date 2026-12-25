package io.github.fortunen.kete.unittests.utils.httpendpointutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.net.http.HttpClient;
import java.time.Duration;

import javax.net.ssl.SSLContext;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.utils.HttpEndpointUtils;

public class createClientBuilderTests {

	@Test
	public void shouldLimitConnectingToTheTimeout() {

		// arrange

		var builder = mock(HttpClient.Builder.class, RETURNS_SELF);

		try (var httpClient = mockStatic(HttpClient.class)) {

			httpClient.when(HttpClient::newBuilder).thenReturn(builder);

			// act

			var result = HttpEndpointUtils.createClientBuilder(5, TlsMaterial.builder().build());

			// assert

			assertThat(result).isSameAs(builder);
			verify(builder).connectTimeout(Duration.ofSeconds(5));
			verify(builder, never()).sslContext(any());
		}
	}

	@Test
	public void shouldUseTheTlsMaterialWhenTlsIsEnabled() throws Exception {

		// arrange

		var tls = mock(TlsMaterial.class);
		var sslContext = SSLContext.getInstance("TLS");
		var builder = mock(HttpClient.Builder.class, RETURNS_SELF);

		when(tls.isEnabled()).thenReturn(true);
		when(tls.getKeyStoreAndTrustStoreSSLContext()).thenReturn(sslContext);

		try (var httpClient = mockStatic(HttpClient.class)) {

			httpClient.when(HttpClient::newBuilder).thenReturn(builder);

			// act

			var result = HttpEndpointUtils.createClientBuilder(5, tls);

			// assert

			assertThat(result).isSameAs(builder);
			verify(builder).sslContext(sslContext);
		}
	}

	@Test
	public void shouldThrowWhenTimeoutIsZero() {

		// act

		var thrown = catchThrowable(() -> HttpEndpointUtils.createClientBuilder(0, TlsMaterial.builder().build()));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("timeoutSeconds must be positive");
	}
}
