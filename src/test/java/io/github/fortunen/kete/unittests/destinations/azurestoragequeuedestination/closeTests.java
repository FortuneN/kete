package io.github.fortunen.kete.unittests.destinations.azurestoragequeuedestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.azure.storage.queue.QueueClient;

import io.github.fortunen.kete.destinations.azurestoragequeue.AzureStorageQueueDestination;
import io.github.fortunen.kete.utils.ValidationUtils;

public class closeTests {

	private AzureStorageQueueDestination destination;

	@BeforeEach
	void setUp() {
		destination = new AzureStorageQueueDestination();
	}

	@AfterEach
	void tearDown() {
		ValidationUtils.tryClose(destination, "destination");
	}

	@Test
	public void shouldClearQueueClientCache() {

		// arrange

		destination.getQueueClientCache().put("test-queue", mock(QueueClient.class));

		// act

		destination.close();

		// assert

		assertThat(destination.getQueueClientCache()).isEmpty();
	}

	@Test
	public void shouldHandleEmptyCache() {

		// act & assert

		assertThatCode(() -> destination.close()).doesNotThrowAnyException();
	}
}
