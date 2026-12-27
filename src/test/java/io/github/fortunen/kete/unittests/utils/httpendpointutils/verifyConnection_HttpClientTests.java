package io.github.fortunen.kete.unittests.utils.httpendpointutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.net.ConnectException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.http.HttpClient;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.testutils.RecordingHttpServer;
import io.github.fortunen.kete.testutils.SilentServer;
import io.github.fortunen.kete.utils.HttpEndpointUtils;

public class verifyConnection_HttpClientTests {

	private static final Duration TIMEOUT = Duration.ofSeconds(5);

	@Test
	public void shouldAskForThePageWithoutSendingAnything() throws Exception {

		// arrange

		try (var server = new RecordingHttpServer(200, "text/plain", "hello"); var httpClient = HttpClient.newHttpClient()) {

			// act

			HttpEndpointUtils.verifyConnection(httpClient, server.getUrl() + "/health?x=1", TIMEOUT);

			// assert

			var received = server.getRequests().getFirst();
			assertThat(received.method()).isEqualTo("GET");
			assertThat(received.uri()).isEqualTo("/health?x=1");
			assertThat(received.text()).isEmpty();
			assertThat(server.getRequests()).hasSize(1);
		}
	}

	@Test
	public void shouldAcceptEveryAnswer() throws Exception {

		for (var status : new int[] { 204, 302, 401, 404, 500, 503 }) {

			// arrange

			try (var server = new RecordingHttpServer(status, "text/plain", ""); var httpClient = HttpClient.newHttpClient()) {

				// act

				var thrown = catchThrowable(() -> HttpEndpointUtils.verifyConnection(httpClient, server.getUrl(), TIMEOUT));

				// assert

				assertThat(thrown).as("HTTP " + status).isNull();
				assertThat(server.getRequests()).hasSize(1);
			}
		}
	}

	@Test
	public void shouldGiveUpOnAServerThatNeverAnswers() throws Exception {

		// arrange

		try (var server = new SilentServer(); var httpClient = HttpClient.newHttpClient()) {

			// act

			var thrown = catchThrowable(() -> HttpEndpointUtils.verifyConnection(httpClient, "http://127.0.0.1:" + server.getPort(), Duration.ofMillis(500)));

			// assert

			assertThat(thrown).isInstanceOf(HttpTimeoutException.class);
			await().atMost(Duration.ofSeconds(5)).until(() -> server.getAcceptedConnections() == 1);
		}
	}

	@Test
	public void shouldFailWhenTheServerHangsUp() throws Exception {

		// arrange

		try (var server = new ServerSocket(0, 0, InetAddress.getLoopbackAddress()); var httpClient = HttpClient.newHttpClient()) {

			// the client tries again on its own, so every connection is dropped

			Thread.ofPlatform().daemon().start(() -> catchThrowable(() -> {
				while (true) {
					server.accept().close();
				}
			}));

			// act

			var thrown = catchThrowable(() -> HttpEndpointUtils.verifyConnection(httpClient, "http://127.0.0.1:" + server.getLocalPort(), TIMEOUT));

			// assert

			assertThat(thrown).isInstanceOf(IOException.class).isNotInstanceOf(HttpTimeoutException.class);
		}
	}

	@Test
	@SuppressWarnings("unchecked")
	public void shouldPassOnTheFailureOfTheClient() throws Exception {

		for (var failure : new Exception[] { new ConnectException("refused"), new InterruptedException("stopped") }) {

			// arrange

			var httpClient = mock(HttpClient.class);
			when(httpClient.send(any(), any(HttpResponse.BodyHandler.class))).thenThrow(failure);

			// act

			var thrown = catchThrowable(() -> HttpEndpointUtils.verifyConnection(httpClient, "http://api.example", TIMEOUT));

			// assert

			assertThat(thrown).isSameAs(failure);
		}
	}

	@Test
	public void shouldThrowWhenHttpClientNull() {

		// act

		var thrown = catchThrowable(() -> HttpEndpointUtils.verifyConnection((HttpClient) null, "http://api.example", TIMEOUT));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("httpClient is required");
	}

	@Test
	public void shouldThrowWhenUriNull() {

		// act

		var thrown = catchThrowable(() -> HttpEndpointUtils.verifyConnection(mock(HttpClient.class), null, TIMEOUT));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("uri is required");
	}

	@Test
	public void shouldThrowWhenTimeoutNull() {

		// act

		var thrown = catchThrowable(() -> HttpEndpointUtils.verifyConnection(mock(HttpClient.class), "http://api.example", null));

		// assert

		assertThat(thrown).isInstanceOf(NullPointerException.class);
	}
}
