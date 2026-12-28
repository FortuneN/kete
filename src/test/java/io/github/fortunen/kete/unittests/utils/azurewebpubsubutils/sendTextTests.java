package io.github.fortunen.kete.unittests.utils.azurewebpubsubutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import com.azure.core.exception.HttpResponseException;
import com.azure.core.http.HttpHeaderName;
import com.azure.messaging.webpubsub.WebPubSubServiceClient;
import com.azure.messaging.webpubsub.WebPubSubServiceClientBuilder;
import com.azure.messaging.webpubsub.models.WebPubSubContentType;

import io.github.fortunen.kete.testutils.RecordingAzureHttpClient;
import io.github.fortunen.kete.utils.AzureWebPubSubUtils;

public class sendTextTests {

	private static final String TEXT = "{\"name\":\"\u20AC \uD83D\uDE00\",\"line\":\"a\\r\\nb\"}";
	private static final byte[] PAYLOAD = TEXT.getBytes(StandardCharsets.UTF_8);

	private WebPubSubServiceClient createClient(RecordingAzureHttpClient httpClient) {
		return new WebPubSubServiceClientBuilder().connectionString("Endpoint=https://events.webpubsub.azure.com;AccessKey=c2VjcmV0;Version=1.0;").httpClient(httpClient).hub("keycloak").buildClient();
	}

	@Test
	public void shouldSendToEveryoneWithoutAGroup() {

		// arrange

		var client = mock(WebPubSubServiceClient.class);

		// act

		AzureWebPubSubUtils.sendText(client, null, "application/json", PAYLOAD);

		// assert

		verify(client).sendToAll(TEXT, WebPubSubContentType.APPLICATION_JSON);
		verifyNoMoreInteractions(client);
	}

	@Test
	public void shouldSendToTheGroup() {

		// arrange

		var client = mock(WebPubSubServiceClient.class);

		// act

		AzureWebPubSubUtils.sendText(client, "admins", "application/json", PAYLOAD);

		// assert

		verify(client).sendToGroup("admins", TEXT, WebPubSubContentType.APPLICATION_JSON);
		verifyNoMoreInteractions(client);
	}

	@Test
	public void shouldSendEveryKindOfJsonAsJson() {

		for (var contentType : new String[] { "application/json", "application/json; charset=utf-8", "application/cloudevents+json" }) {

			// arrange

			var client = mock(WebPubSubServiceClient.class);

			// act

			AzureWebPubSubUtils.sendText(client, null, contentType, PAYLOAD);

			// assert

			verify(client).sendToAll(TEXT, WebPubSubContentType.APPLICATION_JSON);
		}
	}

	@Test
	public void shouldSendEveryOtherTextAsPlainText() {

		for (var contentType : new String[] { "text/plain", "application/xml", "text/csv", "" }) {

			// arrange

			var client = mock(WebPubSubServiceClient.class);

			// act

			AzureWebPubSubUtils.sendText(client, "admins", contentType, PAYLOAD);

			// assert

			verify(client).sendToGroup("admins", TEXT, WebPubSubContentType.TEXT_PLAIN);
		}
	}

	@Test
	public void shouldPutTheTextIntoTheRequestAsItIs() {

		// arrange

		var httpClient = new RecordingAzureHttpClient(202, "");
		var client = createClient(httpClient);

		// act

		AzureWebPubSubUtils.sendText(client, null, "application/json", PAYLOAD);
		AzureWebPubSubUtils.sendText(client, "admins", "text/plain", PAYLOAD);

		// assert

		assertThat(httpClient.getRequests()).hasSize(2);
		assertThat(httpClient.getRequests()).extracting(request -> request.getUrl().getPath()).containsExactly("/api/hubs/keycloak/:send", "/api/hubs/keycloak/groups/admins/:send");
		assertThat(httpClient.getRequests()).extracting(request -> request.getHeaders().getValue(HttpHeaderName.CONTENT_TYPE)).containsExactly("application/json", "text/plain");
		assertThat(httpClient.getBody(0)).isEqualTo(TEXT);
		assertThat(httpClient.getBody(1)).isEqualTo(TEXT);
	}

	@Test
	public void shouldThrowWhenAzureRefusesTheMessage() {

		// arrange

		var client = createClient(new RecordingAzureHttpClient(403, ""));

		// act

		var thrown = catchThrowable(() -> AzureWebPubSubUtils.sendText(client, null, "application/json", PAYLOAD));

		// assert

		assertThat(thrown).isInstanceOfSatisfying(HttpResponseException.class, exception -> assertThat(exception.getResponse().getStatusCode()).isEqualTo(403));
	}

	@Test
	public void shouldPassOnTheExceptionOfTheClient() {

		// arrange

		var failure = new IllegalStateException("connection lost");
		var client = mock(WebPubSubServiceClient.class);

		doThrow(failure).when(client).sendToAll(anyString(), any());
		doThrow(failure).when(client).sendToGroup(anyString(), anyString(), any());

		// act

		var toEveryone = catchThrowable(() -> AzureWebPubSubUtils.sendText(client, null, "application/json", PAYLOAD));
		var toGroup = catchThrowable(() -> AzureWebPubSubUtils.sendText(client, "admins", "application/json", PAYLOAD));

		// assert

		assertThat(toEveryone).isSameAs(failure);
		assertThat(toGroup).isSameAs(failure);
	}

	@Test
	public void shouldThrowWhenAParameterIsNull() {

		// arrange

		var client = mock(WebPubSubServiceClient.class);

		// act

		var withoutClient = catchThrowable(() -> AzureWebPubSubUtils.sendText(null, null, "application/json", PAYLOAD));
		var withoutContentType = catchThrowable(() -> AzureWebPubSubUtils.sendText(client, null, null, PAYLOAD));
		var withoutPayload = catchThrowable(() -> AzureWebPubSubUtils.sendText(client, null, "application/json", null));

		// assert

		assertThat(withoutClient).isExactlyInstanceOf(IllegalStateException.class).hasMessage("client is required");
		assertThat(withoutContentType).isExactlyInstanceOf(IllegalStateException.class).hasMessage("contentType is required");
		assertThat(withoutPayload).isExactlyInstanceOf(IllegalStateException.class).hasMessage("payload is required");
		verifyNoMoreInteractions(client);
	}
}
