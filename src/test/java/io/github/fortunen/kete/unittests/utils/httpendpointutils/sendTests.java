package io.github.fortunen.kete.unittests.utils.httpendpointutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.testutils.RecordingHttpServer;
import io.github.fortunen.kete.testutils.SilentServer;
import io.github.fortunen.kete.utils.HttpEndpointUtils;

public class sendTests {

	private static final HttpRequest REQUEST = HttpRequest.newBuilder(URI.create("http://api.example/events")).build();

	@SuppressWarnings("unchecked")
	private static HttpClient createClient(int status, String body) throws Exception {

		var httpClient = mock(HttpClient.class);
		var response = (HttpResponse<String>) mock(HttpResponse.class);

		when(response.body()).thenReturn(body);
		when(response.statusCode()).thenReturn(status);
		when(httpClient.send(any(), any(HttpResponse.BodyHandler.class))).thenReturn(response);

		return httpClient;
	}

	@Test
	public void shouldSendTheRequestAsItIs() throws Exception {

		// arrange

		try (var server = new RecordingHttpServer(202, "text/plain", "accepted"); var httpClient = HttpClient.newHttpClient()) {

			var request = HttpRequest.newBuilder(URI.create(server.getUrl() + "/events?x=1"))
				.header("x-eventtype", "LOGIN")
				.PUT(HttpRequest.BodyPublishers.ofString("{\"name\":\"\u65E5\u672C\"}"))
				.build();

			// act

			HttpEndpointUtils.send(httpClient, request);

			// assert

			var received = server.getRequests().getFirst();
			assertThat(received.method()).isEqualTo("PUT");
			assertThat(received.uri()).isEqualTo("/events?x=1");
			assertThat(received.text()).isEqualTo("{\"name\":\"\u65E5\u672C\"}");
			assertThat(received.headers().get("x-eventtype")).containsExactly("LOGIN");
			assertThat(server.getRequests()).hasSize(1);
		}
	}

	@Test
	public void shouldAcceptEveryStatusOfSuccess() throws Exception {

		for (var status : new int[] { 200, 201, 204, 299 }) {

			// arrange

			var httpClient = createClient(status, "");

			// act

			var thrown = catchThrowable(() -> HttpEndpointUtils.send(httpClient, REQUEST));

			// assert

			assertThat(thrown).as("HTTP " + status).isNull();
		}
	}

	@Test
	public void shouldFailForEveryOtherStatus() throws Exception {

		for (var status : new int[] { 199, 300, 302, 400, 401, 404, 429, 500, 503 }) {

			// arrange

			var httpClient = createClient(status, "try later");

			// act

			var thrown = catchThrowable(() -> HttpEndpointUtils.send(httpClient, REQUEST));

			// assert

			assertThat(thrown).isInstanceOf(IOException.class).hasMessage("HTTP " + status + " : try later").hasNoCause();
		}
	}

	@Test
	public void shouldTellWhatTheServerAnswered() throws Exception {

		// arrange

		try (var server = new RecordingHttpServer(400, "text/plain", "{\"error\":\"\u540D is unknown\"}\n"); var httpClient = HttpClient.newHttpClient()) {

			var request = HttpRequest.newBuilder(URI.create(server.getUrl())).build();

			// act

			var thrown = catchThrowable(() -> HttpEndpointUtils.send(httpClient, request));

			// assert

			assertThat(thrown).isInstanceOf(IOException.class).hasMessage("HTTP 400 : {\"error\":\"\u540D is unknown\"}\n");
		}
	}

	@Test
	public void shouldTellTheStatusWhenTheServerAnswersWithoutText() throws Exception {

		// arrange

		try (var server = new RecordingHttpServer(503, "text/plain", ""); var httpClient = HttpClient.newHttpClient()) {

			var request = HttpRequest.newBuilder(URI.create(server.getUrl())).build();

			// act

			var thrown = catchThrowable(() -> HttpEndpointUtils.send(httpClient, request));

			// assert

			assertThat(thrown).isInstanceOf(IOException.class).hasMessage("HTTP 503 : ");
		}
	}

	@Test
	public void shouldGiveUpOnAServerThatNeverAnswers() throws Exception {

		// arrange

		try (var server = new SilentServer(); var httpClient = HttpClient.newHttpClient()) {

			var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.getPort())).timeout(Duration.ofMillis(500)).build();

			// act

			var thrown = catchThrowable(() -> HttpEndpointUtils.send(httpClient, request));

			// assert

			assertThat(thrown).isInstanceOf(HttpTimeoutException.class);
			await().atMost(Duration.ofSeconds(5)).until(() -> server.getAcceptedConnections() == 1);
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

			var thrown = catchThrowable(() -> HttpEndpointUtils.send(httpClient, REQUEST));

			// assert

			assertThat(thrown).isSameAs(failure);
		}
	}

	@Test
	public void shouldThrowWhenHttpClientNull() {

		// act

		var thrown = catchThrowable(() -> HttpEndpointUtils.send(null, REQUEST));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("httpClient is required");
	}

	@Test
	public void shouldThrowWhenRequestNull() {

		// arrange

		try (var httpClient = HttpClient.newHttpClient()) {

			// act

			var thrown = catchThrowable(() -> HttpEndpointUtils.send(httpClient, null));

			// assert

			assertThat(thrown).isInstanceOf(NullPointerException.class);
		}
	}
}
