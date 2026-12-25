package io.github.fortunen.kete.unittests.destinations.soapdestination;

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
import io.github.fortunen.kete.destinations.soap.SoapDestination;
import io.github.fortunen.kete.destinations.soap.SoapDestinationConfig;
import io.github.fortunen.kete.utils.ValidationUtils;
import com.nimbusds.oauth2.sdk.token.BearerAccessToken;

public class sendTests {

	private static SoapDestination destination;

	@BeforeAll
	static void setUp() {
		destination = new SoapDestination();
	}

	@AfterAll
	static void tearDown() {
		ValidationUtils.tryClose(destination, "destination");
	}

	@SuppressWarnings("unchecked")
	@Test
	public void shouldSendSoapEnvelopeViaPost() throws Exception {

		// arrange

		var httpClient = mock(HttpClient.class);
		var httpResponse = mock(HttpResponse.class);
		when(httpResponse.statusCode()).thenReturn(200);
		when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(httpResponse);

		destination.setConfig(mock(SoapDestinationConfig.class));
		destination.setHttpClient(httpClient);
		destination.setUrl("http://localhost:8080/ws");
		destination.setUrlTemplated(false);
		destination.setTimeout(Duration.ofSeconds(5));
		destination.setOauthEnabled(false);
		destination.setAuthHeaderName(null);
		destination.setSoapAction("http://example.com/Action");
		destination.setSoapNamespace("http://schemas.xmlsoap.org/soap/envelope/");
		destination.setSoapContentType("text/xml; charset=utf-8");
		destination.setCustomHeaders(Set.of());

		var body = "<MyData>test</MyData>".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("test-realm", "evt-001", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		destination.doSend(message);

		// assert

		var captor = ArgumentCaptor.forClass(HttpRequest.class);
		verify(httpClient).send(captor.capture(), any(HttpResponse.BodyHandler.class));
		var request = captor.getValue();
		assertThat(request.uri().toString()).isEqualTo("http://localhost:8080/ws");
		assertThat(request.method()).isEqualTo("POST");
		assertThat(request.headers().firstValue("SOAPAction")).hasValue("http://example.com/Action");
		assertThat(request.headers().firstValue(SoapDestination.MESSAGE_HEADER_CONTENT_TYPE)).hasValue("text/xml; charset=utf-8");
		assertThat(request.headers().firstValue(SoapDestination.MESSAGE_HEADER_EVENT_KIND)).hasValue(Constants.EVENT);
		assertThat(request.headers().firstValue(SoapDestination.MESSAGE_HEADER_EVENT_TYPE)).hasValue("LOGIN");
	}

	@SuppressWarnings("unchecked")
	@Test
	public void shouldThrowOnNon2xxResponse() throws Exception {

		// arrange

		var httpClient = mock(HttpClient.class);
		var httpResponse = mock(HttpResponse.class);
		when(httpResponse.statusCode()).thenReturn(500);
		when(httpResponse.body()).thenReturn("Internal Server Error");
		when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(httpResponse);

		destination.setConfig(mock(SoapDestinationConfig.class));
		destination.setHttpClient(httpClient);
		destination.setUrl("http://localhost:8080/ws");
		destination.setUrlTemplated(false);
		destination.setTimeout(Duration.ofSeconds(5));
		destination.setOauthEnabled(false);
		destination.setAuthHeaderName(null);
		destination.setSoapAction(null);
		destination.setSoapNamespace("http://schemas.xmlsoap.org/soap/envelope/");
		destination.setSoapContentType("text/xml");
		destination.setCustomHeaders(Set.of());

		var body = "<MyData>test</MyData>".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("test-realm", "evt-001", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		var thrown = catchThrowable(() -> destination.doSend(message));

		// assert

		assertThat(thrown).isInstanceOf(IOException.class).hasMessage("HTTP 500 : Internal Server Error");
	}

	@Test
	public void shouldRejectNullMessage() {

		// act

		var thrown = catchThrowable(() -> destination.doSend(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class);
	}

	@SuppressWarnings("unchecked")
	@Test
	public void shouldAcceptOnly2xxStatuses() throws Exception {

		// arrange

		var httpClient = mock(HttpClient.class);
		var httpResponse = mock(HttpResponse.class);
		when(httpResponse.body()).thenReturn("answer");
		when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(httpResponse);

		destination.setConfig(mock(SoapDestinationConfig.class));
		destination.setHttpClient(httpClient);
		destination.setUrl("http://localhost:8080/ws");
		destination.setUrlTemplated(false);
		destination.setTimeout(Duration.ofSeconds(5));
		destination.setOauthEnabled(false);
		destination.setAuthHeaderName(null);
		destination.setSoapAction(null);
		destination.setSoapContentType("text/xml");
		destination.setCustomHeaders(Set.of());

		var message = new EventMessage("test-realm", "evt-001", new byte[] { 1 }, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		Map.of(200, true, 204, true, 299, true, 300, false, 404, false).forEach((status, accepted) -> {

			when(httpResponse.statusCode()).thenReturn(status);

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

	@SuppressWarnings("unchecked")
	@Test
	public void shouldSendToTheTemplatedUrl() throws Exception {

		// arrange

		var httpClient = mock(HttpClient.class);
		var httpResponse = mock(HttpResponse.class);
		when(httpResponse.statusCode()).thenReturn(200);
		when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(httpResponse);

		destination.setConfig(mock(SoapDestinationConfig.class));
		destination.setHttpClient(httpClient);
		destination.setUrl("http://localhost:8080/${realmLowerCase}/ws");
		destination.setUrlTemplated(true);
		destination.setTimeout(Duration.ofSeconds(5));
		destination.setOauthEnabled(false);
		destination.setAuthHeaderName(null);
		destination.setSoapAction(null);
		destination.setSoapContentType("text/xml");
		destination.setCustomHeaders(Set.of());

		// act

		destination.doSend(new EventMessage("my-realm", "evt-001", new byte[] { 1 }, "LOGIN", "application/json", null, Constants.EVENT, null, null));

		// assert

		var captor = ArgumentCaptor.forClass(HttpRequest.class);
		verify(httpClient).send(captor.capture(), any(HttpResponse.BodyHandler.class));
		assertThat(captor.getValue().uri().toString()).isEqualTo("http://localhost:8080/my-realm/ws");
	}

	@Test
	@SuppressWarnings("unchecked")
	public void shouldSendCustomAuthenticationAndEncodingHeaders() throws Exception {

		// arrange

		var httpClient = mock(HttpClient.class);
		var response = mock(HttpResponse.class);
		var config = mock(SoapDestinationConfig.class);
		when(response.statusCode()).thenReturn(200);
		when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(response);
		when(config.getContentEncodingName()).thenReturn("gzip");
		when(config.getContentTransferEncodingName()).thenReturn("base64");

		var target = new SoapDestination();
		target.setConfig(config);
		target.setHttpClient(httpClient);
		target.setUrl("http://localhost:8080/events");
		target.setSoapNamespace("http://schemas.xmlsoap.org/soap/envelope/");
		target.setSoapContentType("text/xml; charset=utf-8");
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
	@SuppressWarnings("unchecked")
	public void shouldSendTheOAuthTokenInsteadOfTheConfiguredHeader() throws Exception {

		// arrange

		var httpClient = mock(HttpClient.class);
		var response = mock(HttpResponse.class);
		var config = mock(SoapDestinationConfig.class);
		when(response.statusCode()).thenReturn(200);
		when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(response);

		var oauth = mock(OAuthMaterial.class);
		when(oauth.getAccessToken()).thenReturn(new BearerAccessToken("token-1"));

		var target = new SoapDestination();
		target.setConfig(config);
		target.setHttpClient(httpClient);
		target.setUrl("http://localhost:8080/events");
		target.setSoapNamespace("http://schemas.xmlsoap.org/soap/envelope/");
		target.setSoapContentType("text/xml; charset=utf-8");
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
