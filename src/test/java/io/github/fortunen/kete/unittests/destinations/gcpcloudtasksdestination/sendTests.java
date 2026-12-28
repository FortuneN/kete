package io.github.fortunen.kete.unittests.destinations.gcpcloudtasksdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.google.cloud.tasks.v2.CloudTasksGrpc;
import com.google.cloud.tasks.v2.CreateTaskRequest;
import com.google.cloud.tasks.v2.Task;

import io.github.fortunen.kete.Constants;
import io.grpc.CallOptions;
import io.grpc.ClientInterceptor;
import io.grpc.ManagedChannel;
import io.grpc.Status;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.destinations.gcpcloudtasks.GcpCloudTasksDestination;
import io.github.fortunen.kete.destinations.gcpcloudtasks.GcpCloudTasksDestinationConfig;
import io.github.fortunen.kete.testutils.RecordingClientCall;
import io.github.fortunen.kete.utils.ValidationUtils;

public class sendTests {

	private GcpCloudTasksDestination destination;

	@BeforeEach
	void setUp() {
		destination = new GcpCloudTasksDestination();
	}

	@AfterEach
	void tearDown() {
		ValidationUtils.tryClose(destination, "destination");
	}

	@Test
	public void shouldCreateTaskWithCorrectFields() {

		// arrange

		var stub = mock(CloudTasksGrpc.CloudTasksBlockingStub.class);
		when(stub.withInterceptors(any(ClientInterceptor[].class))).thenReturn(stub);
		destination.setConfig(mock(GcpCloudTasksDestinationConfig.class));
		destination.setStub(stub);
		destination.setQueue("my-queue");
		destination.setQueueTemplated(false);
		destination.setTargetUrl("https://example.com/handler");
		destination.setHttpMethod("POST");
		destination.setParentPathPrefix("projects/my-project/locations/us-central1/queues/");
		destination.setCustomHeadersEntrySet(Set.of());

		var body = "test-body".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("test-realm", "evt-001", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		destination.doSend(message);

		// assert

		var captor = ArgumentCaptor.forClass(CreateTaskRequest.class);
		verify(stub).createTask(captor.capture());
		var request = captor.getValue();
		assertThat(request.getParent()).isEqualTo("projects/my-project/locations/us-central1/queues/my-queue");
		var httpRequest = request.getTask().getHttpRequest();
		assertThat(httpRequest.getUrl()).isEqualTo("https://example.com/handler");
		assertThat(httpRequest.getHeadersMap()).containsEntry(Constants.MESSAGE_HEADER_EVENT_KIND, Constants.EVENT);
		assertThat(httpRequest.getHeadersMap()).containsEntry(Constants.MESSAGE_HEADER_EVENT_TYPE, "LOGIN");
		assertThat(httpRequest.getHeadersMap()).containsEntry(Constants.MESSAGE_HEADER_CONTENT_TYPE, "application/json");
	}

	@Test
	public void shouldRejectNullMessage() {

		// act

		var thrown = catchThrowable(() -> destination.doSend(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class);
	}

	@Test
	public void shouldCreateTaskInTemplatedQueue() {

		// arrange

		var channel = mock(ManagedChannel.class);
		var call = new RecordingClientCall<CreateTaskRequest, Task>(Status.OK, Task.getDefaultInstance());
		when(channel.newCall(any(), any())).thenAnswer(invocation -> call);

		var destination = new GcpCloudTasksDestination();
		destination.setConfig(mock(GcpCloudTasksDestinationConfig.class));
		destination.setStub(CloudTasksGrpc.newBlockingStub(channel));
		destination.setQueue("events-${realmLowerCase}");
		destination.setQueueTemplated(true);
		destination.setTargetUrl("https://example.com/handler");
		destination.setHttpMethod("PUT");
		destination.setParentPathPrefix("projects/my-project/locations/us-central1/queues/");
		destination.setCustomHeadersEntrySet(Map.of("tenant", "acme").entrySet());

		var body = "test-body".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("my-realm", "evt-002", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		destination.doSend(message);

		// assert

		var httpRequest = call.getRequest().getTask().getHttpRequest();
		assertThat(httpRequest.getBody().toByteArray()).isEqualTo(body);
		assertThat(httpRequest.getHeadersMap()).containsEntry("tenant", "acme");
		assertThat(call.getRequest().getParent()).isEqualTo("projects/my-project/locations/us-central1/queues/events-my-realm");
		assertThat(call.header("x-goog-request-params")).isEqualTo("parent=projects/my-project/locations/us-central1/queues/events-my-realm");
	}

	@Test
	public void shouldLimitTaskCreationToTheConfiguredTimeout() {

		// arrange

		var channel = mock(ManagedChannel.class);
		var callOptions = ArgumentCaptor.forClass(CallOptions.class);
		var call = new RecordingClientCall<CreateTaskRequest, Task>(Status.OK, Task.getDefaultInstance());
		when(channel.newCall(any(), callOptions.capture())).thenAnswer(invocation -> call);

		destination.setConfig(mock(GcpCloudTasksDestinationConfig.class));
		destination.setStub(CloudTasksGrpc.newBlockingStub(channel));
		destination.setQueue("my-queue");
		destination.setTargetUrl("https://example.com/handler");
		destination.setHttpMethod("POST");
		destination.setParentPathPrefix("projects/my-project/locations/us-central1/queues/");
		destination.setCustomHeadersEntrySet(Set.of());
		destination.setHasTimeoutSeconds(true);
		destination.setTimeout(Duration.ofMinutes(10));

		var message = new EventMessage("test-realm", "evt-003", "test-body".getBytes(StandardCharsets.UTF_8), "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		destination.doSend(message);

		// assert

		assertThat(callOptions.getValue().getDeadline().timeRemaining(TimeUnit.SECONDS)).isBetween(540L, 600L);
		assertThat(call.getRequest().getParent()).isEqualTo("projects/my-project/locations/us-central1/queues/my-queue");
	}
}
