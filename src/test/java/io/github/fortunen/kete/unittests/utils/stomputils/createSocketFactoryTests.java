package io.github.fortunen.kete.unittests.utils.stomputils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import javax.net.SocketFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocketFactory;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.utils.StompUtils;

public class createSocketFactoryTests {

	@Test
	public void shouldOpenPlainSocketsWhenTlsIsDisabled() {

		// arrange

		var tls = mock(TlsMaterial.class);

		// act

		var socketFactory = StompUtils.createSocketFactory(tls);

		// assert

		assertThat(socketFactory).isSameAs(SocketFactory.getDefault());
		verify(tls, never()).getKeyStoreAndTrustStoreSSLContext();
	}

	@Test
	public void shouldOpenSocketsWithTheTlsMaterial() {

		// arrange

		var tls = mock(TlsMaterial.class);
		var sslContext = mock(SSLContext.class);
		var sslSocketFactory = mock(SSLSocketFactory.class);
		when(tls.isEnabled()).thenReturn(true);
		when(sslContext.getSocketFactory()).thenReturn(sslSocketFactory);
		when(tls.getKeyStoreAndTrustStoreSSLContext()).thenReturn(sslContext);

		// act

		var socketFactory = StompUtils.createSocketFactory(tls);

		// assert

		assertThat(socketFactory).isSameAs(sslSocketFactory);
	}

	@Test
	public void shouldThrowWhenTlsNull() {

		// act

		var thrown = catchThrowable(() -> StompUtils.createSocketFactory(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("tls is required");
	}
}
