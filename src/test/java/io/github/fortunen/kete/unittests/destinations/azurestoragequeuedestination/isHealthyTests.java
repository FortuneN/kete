package io.github.fortunen.kete.unittests.destinations.azurestoragequeuedestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import org.junit.jupiter.api.Test;

import com.azure.storage.queue.QueueClient;

import io.github.fortunen.kete.destinations.azurestoragequeue.AzureStorageQueueDestination;

public class isHealthyTests {

	@Test
	public void shouldBeHealthyWithoutAskingTheClient() {

		// arrange

		var queueClient = mock(QueueClient.class);
		var destination = new AzureStorageQueueDestination();
		destination.setQueueClient(queueClient);

		// act

		var healthy = destination.isHealthy();

		// assert

		assertThat(healthy).isTrue();
		verifyNoInteractions(queueClient);
	}
}
