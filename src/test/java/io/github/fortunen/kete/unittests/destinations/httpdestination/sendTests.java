package io.github.fortunen.kete.unittests.destinations.httpdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.OAuthMaterial;
import io.github.fortunen.kete.destinations.http.HttpDestination;
import io.github.fortunen.kete.destinations.http.HttpDestinationConfig;
import io.github.fortunen.kete.utils.ValidationUtils;
import com.nimbusds.oauth2.sdk.token.BearerAccessToken;

@SuppressWarnings("unchecked")
public class sendTests {

	private static HttpDestination destination;

	@BeforeAll
	static void setUp() {
		destination = new HttpDestination();
	}

	@AfterAll
	static void tearDown() {
		ValidationUtils.tryClose(destination, "destination");
	}

	@Test
	public void shouldSendPostRequest() throws Exception {

		// arrange

		var httpClient = mock(HttpClient.class);
		var response = mock(HttpResponse.class);
		when(response.statusCode()).thenReturn(200);
		when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(response);

		destination.setConfig(mock(HttpDestinationConfig.class));
		destination.setHttpClient(httpClient);
		destination.setUrl("http://localhost:8080/webhook");
		destination.setMethod("POST");
		destination.setTimeout(Duration.ofSeconds(10));
		destination.setUrlTemplated(false);
		destination.setOauthEnabled(false);
		destination.setCustomHeaders(Set.of());

		var body = "{\"event\":\"login\"}".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("test-realm", "evt-001", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		destination.doSend(message);

		// assert

		verify(httpClient).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
	}

	@Test
	public void shouldSendWithTemplatedUrl() throws Exception {

		// arrange

		var httpClient = mock(HttpClient.class);
		var response = mock(HttpResponse.class);
		when(response.statusCode()).thenReturn(200);
		when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(response);

		destination.setConfig(mock(HttpDestinationConfig.class));
		destination.setHttpClient(httpClient);
		destination.setUrl("http://localhost:8080/${realmLowerCase}/events");
		destination.setMethod("POST");
		destination.setTimeout(Duration.ofSeconds(10));
		destination.setUrlTemplated(true);
		destination.setOauthEnabled(false);
		destination.setCustomHeaders(Set.of());

		var body = "{\"event\":\"login\"}".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("my-realm", "evt-002", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		destination.doSend(message);

		// assert

		verify(httpClient).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
	}

	@Test
	public void shouldThrowOnNon2xxStatus() throws Exception {

		// arrange

		var httpClient = mock(HttpClient.class);
		var response = mock(HttpResponse.class);
		when(response.statusCode()).thenReturn(500);
		when(response.body()).thenReturn("Internal Server Error");
		when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(response);

		destination.setConfig(mock(HttpDestinationConfig.class));
		destination.setHttpClient(httpClient);
		destination.setUrl("http://localhost:8080/webhook");
		destination.setMethod("POST");
		destination.setTimeout(Duration.ofSeconds(10));
		destination.setUrlTemplated(false);
		destination.setOauthEnabled(false);
		destination.setCustomHeaders(Set.of());

		var body = "test".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("test-realm", "evt-003", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		var thrown = catchThrowable(() -> destination.doSend(message));

		// assert

		assertThat(thrown).isInstanceOf(IOException.class).hasMessage("HTTP 500 : Internal Server Error");
	}

	@Test
	public void shouldThrowWhenMessageIsNull() {

		// act

		var thrown = catchThrowable(() -> destination.doSend(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class);
		assertThat(thrown.getMessage()).isEqualTo("message is required");
	}

	@Test
	public void shouldAcceptOnly2xxStatuses() throws Exception {

		// arrange

		var httpClient = mock(HttpClient.class);
		var response = mock(HttpResponse.class);
		when(response.body()).thenReturn("answer");
		when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(response);

		destination.setConfig(mock(HttpDestinationConfig.class));
		destination.setHttpClient(httpClient);
		destination.setUrl("http://localhost:8080/webhook");
		destination.setMethod("POST");
		destination.setTimeout(Duration.ofSeconds(10));
		destination.setUrlTemplated(false);
		destination.setOauthEnabled(false);
		destination.setCustomHeaders(Set.of());

		var message = new EventMessage("test-realm", "evt-004", new byte[] { 1 }, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		Map.of(200, true, 204, true, 299, true, 300, false, 404, false).forEach((status, accepted) -> {

			when(response.statusCode()).thenReturn(status);

			// act

			var thrown = catchThrowable(() -> destination.doSend(message));

			// assert

			if (accepted) {
				assertThat(thrown).as("status " + status).isNull();
			} else {
				assertThat(thrown).isInstanceOf(IOException.class).hasMessage("HTTP " + status + " : answer");
			}
		});
	}

	@Test
	public void shouldSendCustomAuthenticationAndEncodingHeaders() throws Exception {

		// arrange

		var httpClient = mock(HttpClient.class);
		var response = mock(HttpResponse.class);
		var config = mock(HttpDestinationConfig.class);
		when(response.statusCode()).thenReturn(200);
		when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(response);
		when(config.getContentEncodingName()).thenReturn("gzip");
		when(config.getContentTransferEncodingName()).thenReturn("base64");

		var target = new HttpDestination();
		target.setConfig(config);
		target.setHttpClient(httpClient);
		target.setUrl("http://localhost:8080/events");
		target.setMethod("POST");
		target.setTimeout(Duration.ofSeconds(10));
		target.setAuthHeaderName("X-Api-Key");
		target.setAuthHeaderValue("key-1");
		target.setCustomHeaders(Set.of(Map.entry("x-source", "keycloak"), Map.entry("x-team", "identity")));

		var message = new EventMessage("test-realm", "evt-001", "test-body".getBytes(StandardCharsets.UTF_8), "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		target.doSend(message);

		// assert

		var request = ArgumentCaptor.forClass(HttpRequest.class);
		verify(httpClient).send(request.capture(), any(HttpResponse.BodyHandler.class));
		var headers = request.getValue().headers();
		assertThat(headers.allValues("x-api-key")).containsExactly("key-1");
		assertThat(headers.allValues("x-source")).containsExactly("keycloak");
		assertThat(headers.allValues("x-team")).containsExactly("identity");
		assertThat(headers.allValues("content-encoding")).containsExactly("gzip");
		assertThat(headers.allValues("content-transfer-encoding")).containsExactly("base64");
	}

	@Test
	public void shouldSendTheOAuthTokenInsteadOfTheConfiguredHeader() throws Exception {

		// arrange

		var httpClient = mock(HttpClient.class);
		var response = mock(HttpResponse.class);
		var config = mock(HttpDestinationConfig.class);
		when(response.statusCode()).thenReturn(200);
		when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(response);

		var oauth = mock(OAuthMaterial.class);
		when(oauth.getAccessToken()).thenReturn(new BearerAccessToken("token-1"));

		var target = new HttpDestination();
		target.setConfig(config);
		target.setHttpClient(httpClient);
		target.setUrl("http://localhost:8080/events");
		target.setMethod("POST");
		target.setTimeout(Duration.ofSeconds(10));
		target.setOauth(oauth);
		target.setOauthEnabled(true);
		target.setAuthHeaderName("X-Api-Key");
		target.setAuthHeaderValue("key-1");
		target.setCustomHeaders(Set.of());

		var message = new EventMessage("test-realm", "evt-001", "test-body".getBytes(StandardCharsets.UTF_8), "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		target.doSend(message);

		// assert

		var request = ArgumentCaptor.forClass(HttpRequest.class);
		verify(httpClient).send(request.capture(), any(HttpResponse.BodyHandler.class));
		var headers = request.getValue().headers();
		assertThat(headers.allValues("authorization")).containsExactly("Bearer token-1");
		assertThat(headers.allValues("x-api-key")).isEmpty();
		assertThat(headers.allValues("content-encoding")).isEmpty();
		assertThat(headers.allValues("content-transfer-encoding")).isEmpty();
	}
}
