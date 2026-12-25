package io.github.fortunen.kete.unittests.destinations.gcpcloudtasksdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.google.auth.oauth2.AccessToken;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.cloud.tasks.v2.GetQueueRequest;
import com.google.cloud.tasks.v2.ListQueuesRequest;
import com.google.cloud.tasks.v2.ListQueuesResponse;
import com.google.cloud.tasks.v2.Queue;

import io.github.fortunen.kete.destinations.gcpcloudtasks.GcpCloudTasksDestination;
import io.github.fortunen.kete.destinations.gcpcloudtasks.GcpCloudTasksDestinationConfig;
import io.github.fortunen.kete.testutils.RecordingClientCall;
import io.grpc.CallOptions;
import io.grpc.Channel;
import io.grpc.ClientCall;
import io.grpc.ClientInterceptor;
import io.grpc.MethodDescriptor;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.okhttp.OkHttpChannelBuilder;

public class initializeTests {

	private CallOptions callOptions;
	private ClientCall<?, ?> clientCall;
	private GcpCloudTasksDestination destination;
	private GcpCloudTasksDestinationConfig config;

	@BeforeEach
	void setUp() {

		config = mock(GcpCloudTasksDestinationConfig.class);

		var channelBuilder = OkHttpChannelBuilder.forTarget("localhost:9090").intercept(new ClientInterceptor() {
			@Override
			@SuppressWarnings("unchecked")
			public <TRequest, TResponse> ClientCall<TRequest, TResponse> interceptCall(MethodDescriptor<TRequest, TResponse> method, CallOptions options, Channel next) {
				callOptions = options;
				return (ClientCall<TRequest, TResponse>) clientCall;
			}
		});

		when(config.getQueue()).thenReturn("keycloak");
		when(config.getProject()).thenReturn("my-project");
		when(config.getLocation()).thenReturn("us-central1");
		when(config.getChannelBuilder()).thenReturn(channelBuilder);
		when(config.getTimeout()).thenReturn(Duration.ofSeconds(7));
		when(config.getParentPathPrefix()).thenReturn("projects/my-project/locations/us-central1/queues/");

		destination = new GcpCloudTasksDestination();
		destination.setConfig(config);
	}

	@AfterEach
	void tearDown() {
		destination.getChannel().shutdownNow();
	}

	private <TRequest, TResponse> RecordingClientCall<TRequest, TResponse> answer(Status status, TResponse response) {
		var call = new RecordingClientCall<TRequest, TResponse>(status, response);
		clientCall = call;
		return call;
	}

	@Test
	public void shouldVerifyFixedQueue() {

		// arrange

		var call = this.<GetQueueRequest, Queue>answer(Status.OK, Queue.getDefaultInstance());

		// act

		destination.doInitialize();

		// assert

		assertThat(call.getRequest().getName()).isEqualTo("projects/my-project/locations/us-central1/queues/keycloak");
		assertThat(call.header("x-goog-request-params")).isEqualTo("name=projects/my-project/locations/us-central1/queues/keycloak");
	}

	@Test
	public void shouldVerifyLocationWhenQueueIsTemplated() {

		// arrange

		when(config.isQueueTemplated()).thenReturn(true);
		when(config.getQueue()).thenReturn("events-${realmLowerCase}");
		var call = this.<ListQueuesRequest, ListQueuesResponse>answer(Status.OK, ListQueuesResponse.getDefaultInstance());

		// act

		destination.doInitialize();

		// assert

		assertThat(call.getRequest().getParent()).isEqualTo("projects/my-project/locations/us-central1");
		assertThat(call.header("x-goog-request-params")).isEqualTo("parent=projects/my-project/locations/us-central1");
	}

	@Test
	public void shouldSendCredentialsWhenAuthenticated() {

		// arrange

		when(config.isAuthenticated()).thenReturn(true);
		when(config.getCredentials()).thenReturn(GoogleCredentials.create(new AccessToken("secret-token", null)));
		answer(Status.OK, Queue.getDefaultInstance());

		// act

		destination.doInitialize();

		// assert

		assertThat(callOptions.getCredentials()).isNotNull();
		assertThat(destination.getStub().getCallOptions().getCredentials()).isNotNull();
	}

	@Test
	public void shouldLimitVerificationByTimeout() {

		// arrange

		answer(Status.OK, Queue.getDefaultInstance());

		// act

		destination.doInitialize();

		// assert

		assertThat(callOptions.getCredentials()).isNull();
		assertThat(callOptions.getDeadline().timeRemaining(TimeUnit.SECONDS)).isBetween(1L, 7L);
	}

	@Test
	public void shouldAcceptMissingReadPermission() {

		// arrange

		answer(Status.PERMISSION_DENIED, null);

		// act

		var thrown = catchThrowable(() -> destination.doInitialize());

		// assert

		assertThat(thrown).isNull();
	}

	@Test
	public void shouldFailWhenQueueDoesNotExist() {

		// arrange

		answer(Status.NOT_FOUND, null);

		// act

		var thrown = catchThrowable(() -> destination.doInitialize());

		// assert

		assertThat(thrown).isInstanceOfSatisfying(StatusRuntimeException.class, exception -> assertThat(exception.getStatus().getCode()).isEqualTo(Status.Code.NOT_FOUND));
	}
}
