package io.github.fortunen.kete.unittests.utils.azurestoragequeueutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;

import org.junit.jupiter.api.Test;

import com.azure.storage.queue.QueueClient;
import com.azure.storage.queue.QueueClientBuilder;

import io.github.fortunen.kete.testutils.ThreadUtils;
import io.github.fortunen.kete.utils.AzureStorageQueueUtils;

public class createClientTests {

	private static final String CONNECTION_STRING = "DefaultEndpointsProtocol=https;AccountName=events;AccountKey=c2VjcmV0;EndpointSuffix=core.windows.net";

	@Test
	public void shouldCreateAClientForTheQueue() {

		// arrange

		var clientBuilder = new QueueClientBuilder().connectionString(CONNECTION_STRING);

		// act

		var result = AzureStorageQueueUtils.createClient(clientBuilder, "keycloak");

		// assert

		assertThat(result.getQueueName()).isEqualTo("keycloak");
		assertThat(result.getQueueUrl()).isEqualTo("https://events.queue.core.windows.net/keycloak");
	}

	@Test
	public void shouldLeaveEarlierClientsAlone() {

		// arrange

		var clientBuilder = new QueueClientBuilder().connectionString(CONNECTION_STRING);

		// act

		var first = AzureStorageQueueUtils.createClient(clientBuilder, "queue-1");
		var second = AzureStorageQueueUtils.createClient(clientBuilder, "queue-2");

		// assert

		assertThat(first.getQueueName()).isEqualTo("queue-1");
		assertThat(second.getQueueName()).isEqualTo("queue-2");
	}

	@Test
	public void shouldGiveEveryThreadAClientForItsOwnQueue() {

		// arrange

		var clientBuilder = new QueueClientBuilder().connectionString(CONNECTION_STRING);

		// act

		var wrong = ThreadUtils.countWrongAnswers(number -> AzureStorageQueueUtils.createClient(clientBuilder, "queue-" + number).getQueueName().equals("queue-" + number));

		// assert

		assertThat(wrong).isZero();
	}

	@Test
	public void shouldLockTheSharedBuilderFromTheNameUntilTheClientIsBuilt() {

		// arrange

		var client = mock(QueueClient.class);
		var locked = new ArrayList<Boolean>();
		var clientBuilder = mock(QueueClientBuilder.class);

		when(clientBuilder.queueName(any())).thenAnswer(invocation -> {
			locked.add(Thread.holdsLock(clientBuilder));
			return clientBuilder;
		});
		when(clientBuilder.buildClient()).thenAnswer(invocation -> {
			locked.add(Thread.holdsLock(clientBuilder));
			return client;
		});

		// act

		var result = AzureStorageQueueUtils.createClient(clientBuilder, "keycloak");

		// assert

		assertThat(result).isSameAs(client);
		assertThat(locked).containsExactly(true, true);
		assertThat(Thread.holdsLock(clientBuilder)).isFalse();
	}

	@Test
	public void shouldPassOnTheExceptionOfTheBuilderAndReleaseTheLock() {

		// arrange

		var failure = new IllegalStateException("no credentials");
		var clientBuilder = mock(QueueClientBuilder.class);

		when(clientBuilder.queueName(any())).thenReturn(clientBuilder);
		when(clientBuilder.buildClient()).thenThrow(failure);

		// act

		var thrown = catchThrowable(() -> AzureStorageQueueUtils.createClient(clientBuilder, "keycloak"));

		// assert

		assertThat(thrown).isSameAs(failure);
		assertThat(Thread.holdsLock(clientBuilder)).isFalse();
	}

	@Test
	public void shouldThrowWhenTheQueueIsNull() {

		// arrange

		var clientBuilder = new QueueClientBuilder().connectionString(CONNECTION_STRING);

		// act

		var thrown = catchThrowable(() -> AzureStorageQueueUtils.createClient(clientBuilder, null));

		// assert

		assertThat(thrown).isExactlyInstanceOf(NullPointerException.class).hasMessageContaining("queueName");
	}

	@Test
	public void shouldThrowWhenTheClientBuilderIsNull() {

		// act

		var thrown = catchThrowable(() -> AzureStorageQueueUtils.createClient(null, "keycloak"));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("clientBuilder is required");
	}
}
