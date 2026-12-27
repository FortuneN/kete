package io.github.fortunen.kete.unittests.utils.azurestoragequeueutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import com.azure.core.util.Context;
import com.azure.storage.queue.QueueClient;
import com.azure.storage.queue.QueueClientBuilder;
import com.azure.storage.queue.models.QueueStorageException;

import io.github.fortunen.kete.testutils.RecordingAzureHttpClient;
import io.github.fortunen.kete.utils.AzureStorageQueueUtils;

public class sendTests {

	private static final Duration TIMEOUT = Duration.ofSeconds(7);
	private static final String ACCEPTED = "<?xml version=\"1.0\" encoding=\"utf-8\"?><QueueMessagesList><QueueMessage><MessageId>1</MessageId><InsertionTime>Sun, 27 Dec 2026 10:00:00 GMT</InsertionTime><ExpirationTime>Sun, 03 Jan 2027 10:00:00 GMT</ExpirationTime><PopReceipt>receipt</PopReceipt><TimeNextVisible>Sun, 27 Dec 2026 10:00:00 GMT</TimeNextVisible></QueueMessage></QueueMessagesList>";

	private QueueClient createClient(RecordingAzureHttpClient httpClient) {
		return new QueueClientBuilder().connectionString("AccountName=events;AccountKey=c2VjcmV0").httpClient(httpClient).queueName("keycloak").buildClient();
	}

	@Test
	public void shouldSendWithTheTimeToLive() {

		// arrange

		var client = mock(QueueClient.class);

		// act

		AzureStorageQueueUtils.send(client, "{\"type\":\"LOGIN\"}", Duration.ofMinutes(5), TIMEOUT);

		// assert

		verify(client).sendMessageWithResponse("{\"type\":\"LOGIN\"}", null, Duration.ofMinutes(5), TIMEOUT, Context.NONE);
		verifyNoMoreInteractions(client);
	}

	@Test
	public void shouldLeaveTheTimeToLiveToAzureWhenNoneIsGiven() {

		// arrange

		var client = mock(QueueClient.class);

		// act

		AzureStorageQueueUtils.send(client, "{\"type\":\"LOGIN\"}", null, TIMEOUT);

		// assert

		verify(client).sendMessage("{\"type\":\"LOGIN\"}");
		verifyNoMoreInteractions(client);
	}

	@Test
	public void shouldPutTheTimeToLiveIntoTheRequest() {

		// arrange

		var httpClient = new RecordingAzureHttpClient(201, ACCEPTED);

		// act

		AzureStorageQueueUtils.send(createClient(httpClient), "LOGIN", Duration.ofMinutes(5), TIMEOUT);

		// assert

		assertThat(httpClient.getRequests()).hasSize(1);
		assertThat(httpClient.getRequests().getFirst().getUrl()).hasHost("events.queue.core.windows.net").hasPath("/keycloak/messages").hasParameter("messagettl", "300").hasNoParameter("visibilitytimeout");
		assertThat(httpClient.getBody(0)).contains("<MessageText>LOGIN</MessageText>");
	}

	@Test
	public void shouldPutNoTimeToLiveIntoTheRequestWhenNoneIsGiven() {

		// arrange

		var httpClient = new RecordingAzureHttpClient(201, ACCEPTED);

		// act

		AzureStorageQueueUtils.send(createClient(httpClient), "LOGIN", null, TIMEOUT);

		// assert

		assertThat(httpClient.getRequests()).hasSize(1);
		assertThat(httpClient.getRequests().getFirst().getUrl()).hasHost("events.queue.core.windows.net").hasPath("/keycloak/messages").hasNoParameter("messagettl").hasNoParameter("visibilitytimeout");
		assertThat(httpClient.getBody(0)).contains("<MessageText>LOGIN</MessageText>");
	}

	@Test
	public void shouldThrowWhenAzureRefusesTheMessage() {

		// arrange

		var client = createClient(new RecordingAzureHttpClient(404, "<?xml version=\"1.0\" encoding=\"utf-8\"?><Error><Code>QueueNotFound</Code><Message>The specified queue does not exist.</Message></Error>"));

		// act

		var withoutTimeToLive = catchThrowable(() -> AzureStorageQueueUtils.send(client, "LOGIN", null, TIMEOUT));
		var withTimeToLive = catchThrowable(() -> AzureStorageQueueUtils.send(client, "LOGIN", Duration.ofMinutes(5), TIMEOUT));

		// assert - with a timeout, Azure sends on another thread and wraps the exception

		assertThat(withoutTimeToLive).isInstanceOfSatisfying(QueueStorageException.class, exception -> assertThat(exception.getStatusCode()).isEqualTo(404));
		assertThat(withTimeToLive).rootCause().isInstanceOfSatisfying(QueueStorageException.class, exception -> assertThat(exception.getStatusCode()).isEqualTo(404));
	}

	@Test
	public void shouldPassOnTheExceptionOfTheClient() {

		// arrange

		var failure = new IllegalStateException("Timeout on blocking read");
		var client = mock(QueueClient.class);

		doThrow(failure).when(client).sendMessage(anyString());

		// act

		var thrown = catchThrowable(() -> AzureStorageQueueUtils.send(client, "LOGIN", null, TIMEOUT));

		// assert

		assertThat(thrown).isSameAs(failure);
	}

	@Test
	public void shouldThrowWhenTheClientIsNull() {

		// act

		var thrown = catchThrowable(() -> AzureStorageQueueUtils.send(null, "LOGIN", null, TIMEOUT));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("client is required");
	}
}
