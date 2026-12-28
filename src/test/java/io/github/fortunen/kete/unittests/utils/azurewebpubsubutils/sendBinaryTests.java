package io.github.fortunen.kete.unittests.utils.azurewebpubsubutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.azure.core.exception.HttpResponseException;
import com.azure.core.http.HttpHeaderName;
import com.azure.core.http.rest.RequestOptions;
import com.azure.core.util.BinaryData;
import com.azure.messaging.webpubsub.WebPubSubServiceClient;
import com.azure.messaging.webpubsub.WebPubSubServiceClientBuilder;
import com.azure.messaging.webpubsub.models.WebPubSubContentType;

import io.github.fortunen.kete.testutils.RecordingAzureHttpClient;
import io.github.fortunen.kete.utils.AzureWebPubSubUtils;

public class sendBinaryTests {

	// no valid UTF-8: decoded as text, it would come out different

	private static final byte[] PAYLOAD = { 0, (byte) 0xFF, (byte) 0xC3, 0x28, 13, 10 };

	private WebPubSubServiceClient createClient(RecordingAzureHttpClient httpClient) {
		return new WebPubSubServiceClientBuilder().connectionString("Endpoint=https://events.webpubsub.azure.com;AccessKey=c2VjcmV0;Version=1.0;").httpClient(httpClient).hub("keycloak").buildClient();
	}

	@Test
	public void shouldSendToEveryoneWithoutAGroup() {

		// arrange

		var body = ArgumentCaptor.forClass(BinaryData.class);
		var client = mock(WebPubSubServiceClient.class);

		// act

		AzureWebPubSubUtils.sendBinary(client, null, PAYLOAD);

		// assert

		verify(client).sendToAllWithResponse(body.capture(), eq(WebPubSubContentType.APPLICATION_OCTET_STREAM), eq(6L), any(RequestOptions.class));
		verifyNoMoreInteractions(client);
		assertThat(body.getValue().toBytes()).isEqualTo(PAYLOAD);
	}

	@Test
	public void shouldSendToTheGroup() {

		// arrange

		var body = ArgumentCaptor.forClass(BinaryData.class);
		var client = mock(WebPubSubServiceClient.class);

		// act

		AzureWebPubSubUtils.sendBinary(client, "admins", PAYLOAD);

		// assert

		verify(client).sendToGroupWithResponse(eq("admins"), body.capture(), eq(WebPubSubContentType.APPLICATION_OCTET_STREAM), eq(6L), any(RequestOptions.class));
		verifyNoMoreInteractions(client);
		assertThat(body.getValue().toBytes()).isEqualTo(PAYLOAD);
	}

	@Test
	public void shouldPutTheBytesIntoTheRequestAsTheyAre() {

		// arrange

		var httpClient = new RecordingAzureHttpClient(202, "");
		var client = createClient(httpClient);

		// act

		AzureWebPubSubUtils.sendBinary(client, null, PAYLOAD);
		AzureWebPubSubUtils.sendBinary(client, "admins", PAYLOAD);

		// assert

		assertThat(httpClient.getRequests()).hasSize(2);
		assertThat(httpClient.getRequests()).extracting(request -> request.getUrl().getPath()).containsExactly("/api/hubs/keycloak/:send", "/api/hubs/keycloak/groups/admins/:send");

		for (var request : httpClient.getRequests()) {
			assertThat(request.getHeaders().getValue(HttpHeaderName.CONTENT_TYPE)).isEqualTo("application/octet-stream");
			assertThat(request.getHeaders().getValue(HttpHeaderName.CONTENT_LENGTH)).isEqualTo("6");
			assertThat(request.getBodyAsBinaryData().toBytes()).isEqualTo(PAYLOAD);
		}
	}

	@Test
	public void shouldThrowWhenAzureRefusesTheMessage() {

		// arrange

		var client = createClient(new RecordingAzureHttpClient(413, ""));

		for (var group : new String[] { null, "admins" }) {

			// act

			var thrown = catchThrowable(() -> AzureWebPubSubUtils.sendBinary(client, group, PAYLOAD));

			// assert

			assertThat(thrown).isInstanceOfSatisfying(HttpResponseException.class, exception -> assertThat(exception.getResponse().getStatusCode()).isEqualTo(413));
		}
	}

	@Test
	public void shouldPassOnTheExceptionOfTheClient() {

		// arrange

		var failure = new IllegalStateException("connection lost");
		var client = mock(WebPubSubServiceClient.class);

		doThrow(failure).when(client).sendToAllWithResponse(any(), any(), anyLong(), any());
		doThrow(failure).when(client).sendToGroupWithResponse(anyString(), any(), any(), anyLong(), any());

		// act

		var toEveryone = catchThrowable(() -> AzureWebPubSubUtils.sendBinary(client, null, PAYLOAD));
		var toGroup = catchThrowable(() -> AzureWebPubSubUtils.sendBinary(client, "admins", PAYLOAD));

		// assert

		assertThat(toEveryone).isSameAs(failure);
		assertThat(toGroup).isSameAs(failure);
	}

	@Test
	public void shouldThrowWhenAParameterIsNull() {

		// arrange

		var client = mock(WebPubSubServiceClient.class);

		// act

		var withoutClient = catchThrowable(() -> AzureWebPubSubUtils.sendBinary(null, null, PAYLOAD));
		var withoutPayload = catchThrowable(() -> AzureWebPubSubUtils.sendBinary(client, null, null));

		// assert

		assertThat(withoutClient).isExactlyInstanceOf(IllegalStateException.class).hasMessage("client is required");
		assertThat(withoutPayload).isExactlyInstanceOf(IllegalStateException.class).hasMessage("payload is required");
		verifyNoMoreInteractions(client);
	}
}
