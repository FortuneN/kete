package io.github.fortunen.kete.unittests.utils.azureutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.withSettings;

import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.SSLException;

import com.azure.core.http.HttpClient;
import com.azure.core.http.netty.NettyAsyncHttpClientBuilder;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.utils.AzureUtils;
import io.netty.buffer.ByteBufAllocator;

class createHttpClientTests {

	@Test
	void shouldReturnHttpClientWhenTlsDisabled() {

		// arrange

		var tls = TlsMaterial.builder()
			.withEnabled(false)
			.build();

		// act

		var client = AzureUtils.createHttpClient(tls, Duration.ofSeconds(10), null);

		// assert

		assertThat(client).isNotNull();
		assertThat(client).isInstanceOf(HttpClient.class);
	}

	@Test
	void shouldReturnHttpClientWhenTlsEnabled() {

		// arrange

		var tls = TlsMaterial.builder()
			.withEnabled(true)
			.build();

		// act

		var client = AzureUtils.createHttpClient(tls, Duration.ofSeconds(10), null);

		// assert

		assertThat(client).isNotNull();
		assertThat(client).isInstanceOf(HttpClient.class);
	}

	@Test
	void shouldReturnHttpClientWhenTlsEnabledWithServerHostNames() {

		// arrange

		var tls = TlsMaterial.builder()
			.withEnabled(true)
			.withServerHostNames(new String[]{"localhost"})
			.withKeyPassword("changeit")
			.build();

		// act

		var client = AzureUtils.createHttpClient(tls, Duration.ofSeconds(10), null);

		// assert

		assertThat(client).isNotNull();
	}

	@Test
	void shouldLimitConnectingReadingWritingAndTheWaitForAnAnswer() {

		// arrange

		var tls = TlsMaterial.builder()
			.withEnabled(false)
			.build();

		try (var builders = mockConstruction(NettyAsyncHttpClientBuilder.class, withSettings().defaultAnswer(RETURNS_SELF))) {

			// act

			AzureUtils.createHttpClient(tls, Duration.ofSeconds(30), Duration.ofSeconds(5));

			// assert

			var builder = builders.constructed().getFirst();
			verify(builder).connectTimeout(Duration.ofSeconds(30));
			verify(builder).readTimeout(Duration.ofSeconds(30));
			verify(builder).writeTimeout(Duration.ofSeconds(30));
			verify(builder).responseTimeout(Duration.ofSeconds(5));
		}
	}

	@Test
	void shouldLimitConnectingReadingWritingAndTheWaitForAnAnswerWithTls() {

		// arrange

		var tls = TlsMaterial.builder()
			.withEnabled(true)
			.build();

		try (var builders = mockConstruction(NettyAsyncHttpClientBuilder.class, withSettings().defaultAnswer(RETURNS_SELF))) {

			// act

			AzureUtils.createHttpClient(tls, Duration.ofSeconds(30), Duration.ofSeconds(5));

			// assert

			var builder = builders.constructed().getFirst();
			verify(builder).connectTimeout(Duration.ofSeconds(30));
			verify(builder).readTimeout(Duration.ofSeconds(30));
			verify(builder).writeTimeout(Duration.ofSeconds(30));
			verify(builder).responseTimeout(Duration.ofSeconds(5));
		}
	}

	@Test
	void shouldReturnHttpClientWithShortTimeout() {

		// arrange

		var tls = TlsMaterial.builder()
			.withEnabled(false)
			.build();

		// act

		var client = AzureUtils.createHttpClient(tls, Duration.ofMillis(500), null);

		// assert

		assertThat(client).isNotNull();
	}

	@Test
	void shouldTrustTheTrustStoreAndPresentTheClientCertificate() throws Exception {

		// arrange

		var tls = TlsMaterial.builder()
			.withEnabled(true)
			.withServerHostNames(new String[] { "localhost" })
			.withKeyPassword("changeit")
			.build();
		var server = tls.getServerKeyStoreSSLContext().createSSLEngine();
		var reactorClient = new AtomicReference<reactor.netty.http.client.HttpClient>();

		server.setUseClientMode(false);
		server.setNeedClientAuth(true);

		// act

		try (var builders = mockConstruction(NettyAsyncHttpClientBuilder.class, withSettings().defaultAnswer(RETURNS_SELF), (builder, context) -> reactorClient.set((reactor.netty.http.client.HttpClient) context.arguments().get(0)))) {
			AzureUtils.createHttpClient(tls, Duration.ofSeconds(10), null);
		}

		// assert

		var client = reactorClient.get().configuration().sslProvider().getSslContext().newEngine(ByteBufAllocator.DEFAULT, "localhost", 443);

		handshake(client, server);

		assertThat(client.getSession().getPeerPrincipal().getName()).isEqualTo("CN=Test Server");
		assertThat(server.getSession().getPeerPrincipal().getName()).isEqualTo("CN=Test Client");
	}

	private static void handshake(SSLEngine client, SSLEngine server) throws SSLException {

		var toServer = ByteBuffer.allocate(256 * 1024);
		var toClient = ByteBuffer.allocate(256 * 1024);

		for (var round = 0; round < 5; round++) {
			answer(client, toClient, toServer);
			answer(server, toServer, toClient);
		}
	}

	private static void answer(SSLEngine engine, ByteBuffer incoming, ByteBuffer outgoing) throws SSLException {

		incoming.flip();

		for (var step = 0; step < 10; step++) {
			engine.unwrap(incoming, ByteBuffer.allocate(engine.getSession().getApplicationBufferSize()));
			runTasks(engine);
			engine.wrap(ByteBuffer.allocate(0), outgoing);
			runTasks(engine);
		}

		incoming.compact();
	}

	private static void runTasks(SSLEngine engine) {

		for (var task = engine.getDelegatedTask(); task != null; task = engine.getDelegatedTask()) {
			task.run();
		}
	}
}
