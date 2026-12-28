package io.github.fortunen.kete.unittests.utils.azurewebpubsubutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;

import org.junit.jupiter.api.Test;

import com.azure.messaging.webpubsub.WebPubSubServiceClient;
import com.azure.messaging.webpubsub.WebPubSubServiceClientBuilder;
import com.azure.messaging.webpubsub.models.WebPubSubContentType;

import io.github.fortunen.kete.testutils.RecordingAzureHttpClient;
import io.github.fortunen.kete.testutils.ThreadUtils;
import io.github.fortunen.kete.utils.AzureWebPubSubUtils;

public class createClientTests {

	private static final String CONNECTION_STRING = "Endpoint=https://events.webpubsub.azure.com;AccessKey=c2VjcmV0;Version=1.0;";

	@Test
	public void shouldCreateAClientForEachHub() {

		// arrange

		var httpClient = new RecordingAzureHttpClient(202, "");
		var clientBuilder = new WebPubSubServiceClientBuilder().connectionString(CONNECTION_STRING).httpClient(httpClient);

		// act

		var first = AzureWebPubSubUtils.createClient(clientBuilder, "hub_1");
		var second = AzureWebPubSubUtils.createClient(clientBuilder, "hub_2");

		first.sendToAll("LOGIN", WebPubSubContentType.TEXT_PLAIN);
		second.sendToAll("LOGIN", WebPubSubContentType.TEXT_PLAIN);

		// assert

		assertThat(httpClient.getRequests()).extracting(request -> request.getUrl().getPath()).containsExactly("/api/hubs/hub_1/:send", "/api/hubs/hub_2/:send");
	}

	@Test
	public void shouldGiveEveryThreadAClientForItsOwnHub() {

		// arrange - a client does not tell its hub, but its requests do

		var path = new ThreadLocal<String>();
		var answers = new RecordingAzureHttpClient(202, "");
		var clientBuilder = new WebPubSubServiceClientBuilder().connectionString(CONNECTION_STRING).httpClient(request -> {
			path.set(request.getUrl().getPath());
			return answers.send(request);
		});

		// act

		var wrong = ThreadUtils.countWrongAnswers(number -> {
			AzureWebPubSubUtils.createClient(clientBuilder, "hub_" + number).sendToAll("LOGIN", WebPubSubContentType.TEXT_PLAIN);
			return path.get().equals("/api/hubs/hub_" + number + "/:send");
		});

		// assert

		assertThat(wrong).isZero();
	}

	@Test
	public void shouldLockTheSharedBuilderFromTheHubUntilTheClientIsBuilt() {

		// arrange

		var client = mock(WebPubSubServiceClient.class);
		var locked = new ArrayList<Boolean>();
		var clientBuilder = mock(WebPubSubServiceClientBuilder.class);

		when(clientBuilder.hub(any())).thenAnswer(invocation -> {
			locked.add(Thread.holdsLock(clientBuilder));
			return clientBuilder;
		});
		when(clientBuilder.buildClient()).thenAnswer(invocation -> {
			locked.add(Thread.holdsLock(clientBuilder));
			return client;
		});

		// act

		var result = AzureWebPubSubUtils.createClient(clientBuilder, "keycloak");

		// assert

		assertThat(result).isSameAs(client);
		assertThat(locked).containsExactly(true, true);
		assertThat(Thread.holdsLock(clientBuilder)).isFalse();
	}

	@Test
	public void shouldPassOnTheExceptionOfTheBuilderAndReleaseTheLock() {

		// arrange

		var failure = new IllegalStateException("no credentials");
		var clientBuilder = mock(WebPubSubServiceClientBuilder.class);

		when(clientBuilder.hub(any())).thenReturn(clientBuilder);
		when(clientBuilder.buildClient()).thenThrow(failure);

		// act

		var thrown = catchThrowable(() -> AzureWebPubSubUtils.createClient(clientBuilder, "keycloak"));

		// assert

		assertThat(thrown).isSameAs(failure);
		assertThat(Thread.holdsLock(clientBuilder)).isFalse();
	}

	@Test
	public void shouldThrowWhenTheHubIsNull() {

		// arrange

		var clientBuilder = new WebPubSubServiceClientBuilder().connectionString(CONNECTION_STRING);

		// act

		var thrown = catchThrowable(() -> AzureWebPubSubUtils.createClient(clientBuilder, null));

		// assert

		assertThat(thrown).isExactlyInstanceOf(NullPointerException.class).hasMessageContaining("hub");
	}

	@Test
	public void shouldThrowWhenTheClientBuilderIsNull() {

		// act

		var thrown = catchThrowable(() -> AzureWebPubSubUtils.createClient(null, "keycloak"));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("clientBuilder is required");
	}
}
