package io.github.fortunen.kete.unittests.utils.httpendpointutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.awaitility.Awaitility.await;

import java.net.http.HttpTimeoutException;
import java.time.Duration;

import javax.net.ssl.SSLHandshakeException;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.testutils.RecordingHttpServer;
import io.github.fortunen.kete.testutils.SilentServer;
import io.github.fortunen.kete.utils.HttpEndpointUtils;

public class verifyConnection_TlsMaterialTests {

	private static final Duration TIMEOUT = Duration.ofSeconds(5);

	private static TlsMaterial createTls() {
		return TlsMaterial.builder().withEnabled(true).withServerHostNames(new String[] { "127.0.0.1" }).build();
	}

	@Test
	public void shouldAskForThePageWithoutTls() throws Exception {

		// arrange

		try (var server = new RecordingHttpServer(404, "text/plain", "not found")) {

			// act

			HttpEndpointUtils.verifyConnection(server.getUrl() + "/events", TIMEOUT, TlsMaterial.builder().build());

			// assert

			var received = server.getRequests().getFirst();
			assertThat(received.method()).isEqualTo("GET");
			assertThat(received.uri()).isEqualTo("/events");
			assertThat(received.text()).isEmpty();
		}
	}

	@Test
	public void shouldTrustTheCertificatesOfTheTlsMaterialAndSendItsClientCertificate() throws Exception {

		// arrange

		var tls = createTls();

		try (var server = new RecordingHttpServer(tls, 200, "text/plain", "")) {

			// act

			HttpEndpointUtils.verifyConnection(server.getUrl(), TIMEOUT, tls);

			// assert

			var received = server.getRequests().getFirst();
			assertThat(received.method()).isEqualTo("GET");
			assertThat(received.clientCertificate()).isEqualTo(tls.getKeyStore().getCertificate("client-key"));
		}
	}

	@Test
	public void shouldNotTrustAnUnknownCertificate() throws Exception {

		// arrange

		try (var server = new RecordingHttpServer(createTls(), 200, "text/plain", "")) {

			for (var tls : new TlsMaterial[] { TlsMaterial.builder().build(), TlsMaterial.builder().withEnabled(true).build() }) {

				// act

				var thrown = catchThrowable(() -> HttpEndpointUtils.verifyConnection(server.getUrl(), TIMEOUT, tls));

				// assert

				assertThat(thrown).isInstanceOf(SSLHandshakeException.class);
				assertThat(server.getRequests()).isEmpty();
			}
		}
	}

	@Test
	public void shouldGiveUpOnAServerThatNeverAnswers() throws Exception {

		// arrange

		try (var server = new SilentServer()) {

			// act

			var thrown = catchThrowable(() -> HttpEndpointUtils.verifyConnection("http://127.0.0.1:" + server.getPort(), Duration.ofMillis(500), TlsMaterial.builder().build()));

			// assert

			assertThat(thrown).isInstanceOf(HttpTimeoutException.class);
			await().atMost(Duration.ofSeconds(5)).until(() -> server.getAcceptedConnections() == 1);
		}
	}

	@Test
	public void shouldThrowWhenTlsNull() {

		// act

		var thrown = catchThrowable(() -> HttpEndpointUtils.verifyConnection("http://api.example", TIMEOUT, null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("tls is required");
	}

	@Test
	public void shouldThrowWhenUriNull() {

		// act

		var thrown = catchThrowable(() -> HttpEndpointUtils.verifyConnection((String) null, TIMEOUT, TlsMaterial.builder().build()));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("uri is required");
	}

	@Test
	public void shouldThrowWhenTimeoutNull() {

		// act

		var thrown = catchThrowable(() -> HttpEndpointUtils.verifyConnection("http://api.example", null, TlsMaterial.builder().build()));

		// assert

		assertThat(thrown).isInstanceOf(NullPointerException.class);
	}
}
