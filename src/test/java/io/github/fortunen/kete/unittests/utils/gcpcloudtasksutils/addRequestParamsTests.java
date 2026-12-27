package io.github.fortunen.kete.unittests.utils.gcpcloudtasksutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.google.cloud.tasks.v2.CloudTasksGrpc.CloudTasksBlockingStub;
import com.google.cloud.tasks.v2.GetQueueRequest;

import io.github.fortunen.kete.testutils.FakeCloudTasks;
import io.github.fortunen.kete.utils.GcpCloudTasksUtils;
import io.grpc.ManagedChannel;
import io.grpc.Status;
import io.grpc.okhttp.OkHttpChannelBuilder;

public class addRequestParamsTests {

	private FakeCloudTasks server;
	private ManagedChannel channel;
	private CloudTasksBlockingStub stub;

	@BeforeEach
	void setUp() throws Exception {
		server = new FakeCloudTasks(Status.OK);
		channel = OkHttpChannelBuilder.forTarget(server.getTarget()).usePlaintext().build();
		stub = GcpCloudTasksUtils.createStub(channel, null);
	}

	@AfterEach
	void tearDown() {
		channel.shutdownNow();
		server.close();
	}

	@Test
	public void shouldSendTheHeaderThatGoogleRoutesBy() {

		// act

		GcpCloudTasksUtils.addRequestParams(stub, "name=projects/p/locations/l/queues/q").getQueue(GetQueueRequest.getDefaultInstance());

		// assert

		assertThat(server.getHeader("x-goog-request-params")).containsExactly("name=projects/p/locations/l/queues/q");
	}

	@Test
	public void shouldNotChangeTheGivenStub() {

		// arrange

		var withParams = GcpCloudTasksUtils.addRequestParams(stub, "name=q");

		// act

		stub.getQueue(GetQueueRequest.getDefaultInstance());
		withParams.getQueue(GetQueueRequest.getDefaultInstance());

		// assert

		assertThat(withParams).isNotSameAs(stub);
		assertThat(server.getHeader("x-goog-request-params")).containsExactly(null, "name=q");
	}

	@Test
	public void shouldThrowWhenTheStubIsNull() {

		// act

		var thrown = catchThrowable(() -> GcpCloudTasksUtils.addRequestParams(null, "name=q"));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("stub is required");
	}

	@Test
	public void shouldThrowWhenTheParamsAreNull() {

		// act

		var thrown = catchThrowable(() -> GcpCloudTasksUtils.addRequestParams(stub, null));

		// assert

		assertThat(thrown).isExactlyInstanceOf(NullPointerException.class);
	}
}
