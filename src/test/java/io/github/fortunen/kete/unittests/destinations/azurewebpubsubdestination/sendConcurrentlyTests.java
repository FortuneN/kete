package io.github.fortunen.kete.unittests.destinations.azurewebpubsubdestination;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import com.azure.messaging.webpubsub.WebPubSubServiceClient;
import com.azure.messaging.webpubsub.WebPubSubServiceClientBuilder;
import com.azure.messaging.webpubsub.models.WebPubSubContentType;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.destinations.azurewebpubsub.AzureWebPubSubDestination;
import io.github.fortunen.kete.destinations.azurewebpubsub.AzureWebPubSubDestinationConfig;

public class sendConcurrentlyTests {

	// all pooled destinations of a route share one client builder

	@Test
	public void shouldSendEachEventToItsOwnHubWhenDestinationsShareTheBuilder() {

		// arrange

		var alpha = mock(WebPubSubServiceClient.class);
		var beta = mock(WebPubSubServiceClient.class);
		var clients = Map.of("events-alpha", alpha, "events-beta", beta);
		var bothSet = new CountDownLatch(2);
		var current = new AtomicReference<String>();
		var builder = mock(WebPubSubServiceClientBuilder.class);
		when(builder.hub(anyString())).thenAnswer(invocation -> {
			current.set(invocation.getArgument(0));
			bothSet.countDown();
			bothSet.await(300, TimeUnit.MILLISECONDS); // time enough for the other destination to get in between
			return builder;
		});
		when(builder.buildClient()).thenAnswer(invocation -> clients.get(current.get()));

		// act

		CompletableFuture.allOf(
			CompletableFuture.runAsync(() -> createDestination(builder).doSend(createMessage("alpha"))),
			CompletableFuture.runAsync(() -> createDestination(builder).doSend(createMessage("beta")))
		).join();

		// assert

		verify(alpha).sendToAll("{\"realm\":\"alpha\"}", WebPubSubContentType.APPLICATION_JSON);
		verify(beta).sendToAll("{\"realm\":\"beta\"}", WebPubSubContentType.APPLICATION_JSON);
	}

	private AzureWebPubSubDestination createDestination(WebPubSubServiceClientBuilder builder) {

		var destination = new AzureWebPubSubDestination();
		destination.setConfig(mock(AzureWebPubSubDestinationConfig.class));
		destination.setHubTemplated(true);
		destination.setHub("events-${realmLowerCase}");
		destination.setWebPubSubClientBuilder(builder);

		return destination;
	}

	private EventMessage createMessage(String realm) {
		return new EventMessage(realm, "evt-1", ("{\"realm\":\"" + realm + "\"}").getBytes(), "LOGIN", "application/json", null, Constants.EVENT, null, null);
	}
}
