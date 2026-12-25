package io.github.fortunen.kete.unittests.destinations.azurestoragequeuedestination;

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

import com.azure.storage.queue.QueueClient;
import com.azure.storage.queue.QueueClientBuilder;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.destinations.azurestoragequeue.AzureStorageQueueDestination;
import io.github.fortunen.kete.destinations.azurestoragequeue.AzureStorageQueueDestinationConfig;

public class sendConcurrentlyTests {

	// all pooled destinations of a route share one client builder

	@Test
	public void shouldSendEachEventToItsOwnQueueWhenDestinationsShareTheBuilder() {

		// arrange

		var alpha = mock(QueueClient.class);
		var beta = mock(QueueClient.class);
		var clients = Map.of("events-alpha", alpha, "events-beta", beta);
		var bothSet = new CountDownLatch(2);
		var current = new AtomicReference<String>();
		var builder = mock(QueueClientBuilder.class);
		when(builder.queueName(anyString())).thenAnswer(invocation -> {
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

		verify(alpha).sendMessage("{\"realm\":\"alpha\"}");
		verify(beta).sendMessage("{\"realm\":\"beta\"}");
	}

	private AzureStorageQueueDestination createDestination(QueueClientBuilder builder) {

		var destination = new AzureStorageQueueDestination();
		destination.setConfig(mock(AzureStorageQueueDestinationConfig.class));
		destination.setQueueTemplated(true);
		destination.setQueue("events-${realmLowerCase}");
		destination.setQueueClientBuilder(builder);

		return destination;
	}

	private EventMessage createMessage(String realm) {
		return new EventMessage(realm, "evt-1", ("{\"realm\":\"" + realm + "\"}").getBytes(), "LOGIN", "application/json", null, Constants.EVENT, null, null);
	}
}
