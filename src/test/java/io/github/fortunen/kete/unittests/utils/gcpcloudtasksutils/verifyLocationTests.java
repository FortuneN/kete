package io.github.fortunen.kete.unittests.utils.gcpcloudtasksutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Duration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.google.cloud.tasks.v2.ListQueuesRequest;

import io.github.fortunen.kete.testutils.RecordingHttpServer;
import io.github.fortunen.kete.testutils.FakeCloudTasks;
import io.github.fortunen.kete.testutils.PortUtils;
import io.github.fortunen.kete.testutils.SilentServer;
import io.github.fortunen.kete.utils.GcpCloudTasksUtils;
import io.grpc.Channel;
import io.grpc.ManagedChannel;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.okhttp.OkHttpChannelBuilder;

public class verifyLocationTests {

	private static final Duration TIMEOUT = Duration.ofSeconds(10);
	private static final String PATH = "projects/my-project/locations/europe-west1";

	private ManagedChannel channel;

	@AfterEach
	void tearDown() {
		if (channel != null) {
			channel.shutdownNow();
		}
	}

	private void verify(String target, Duration timeout) {
		channel = OkHttpChannelBuilder.forTarget(target).usePlaintext().build();
		GcpCloudTasksUtils.verifyLocation(GcpCloudTasksUtils.createStub(channel, null), PATH, timeout);
	}

	@Test
	public void shouldAskForTheQueuesOfTheLocation() throws Exception {

		// arrange

		try (var server = new FakeCloudTasks(Status.OK)) {

			// act

			verify(server.getTarget(), TIMEOUT);

			// assert

			assertThat(server.getRequests()).containsExactly(ListQueuesRequest.newBuilder().setParent(PATH).setPageSize(1).build());
			assertThat(server.getHeader("x-goog-request-params")).containsExactly("parent=" + PATH);
		}
	}

	@Test
	public void shouldAcceptAMissingPermissionToRead() throws Exception {

		// arrange

		try (var server = new FakeCloudTasks(Status.PERMISSION_DENIED)) {

			// act & assert

			assertThatCode(() -> verify(server.getTarget(), TIMEOUT)).doesNotThrowAnyException();
			assertThat(server.getRequests()).hasSize(1);
		}
	}

	@Test
	public void shouldThrowForEveryOtherAnswer() throws Exception {

		for (var status : new Status[] { Status.NOT_FOUND, Status.UNAUTHENTICATED, Status.UNAVAILABLE, Status.INTERNAL, Status.RESOURCE_EXHAUSTED }) {

			// arrange

			try (var server = new FakeCloudTasks(status.withDescription("refused by the server"))) {

				// act

				var thrown = catchThrowable(() -> verify(server.getTarget(), TIMEOUT));

				// assert

				assertThat(thrown).isInstanceOfSatisfying(StatusRuntimeException.class, exception -> {
					assertThat(exception.getStatus().getCode()).isEqualTo(status.getCode());
					assertThat(exception.getStatus().getDescription()).isEqualTo("refused by the server");
				});
			}

			channel.shutdownNow();
		}
	}

	@Test
	public void shouldStopWaitingForAServerThatNeverAnswers() throws Exception {

		// arrange

		try (var server = new SilentServer()) {

			// act

			var thrown = catchThrowable(() -> verify(server.getHost() + ":" + server.getPort(), Duration.ofSeconds(1)));

			// assert

			assertThat(thrown).isInstanceOfSatisfying(StatusRuntimeException.class, exception -> assertThat(exception.getStatus().getCode()).isEqualTo(Status.Code.DEADLINE_EXCEEDED));
		}
	}

	@Test
	public void shouldThrowWhenNothingListens() {

		// arrange

		var target = "127.0.0.1:" + PortUtils.findFreePort();

		// act

		var thrown = catchThrowable(() -> verify(target, TIMEOUT));

		// assert

		assertThat(thrown).isInstanceOfSatisfying(StatusRuntimeException.class, exception -> assertThat(exception.getStatus().getCode()).isEqualTo(Status.Code.UNAVAILABLE));
	}

	@Test
	public void shouldThrowWhenTheServerDoesNotSpeakGrpc() throws Exception {

		// arrange

		try (var server = new RecordingHttpServer(200, "text/html", "<html></html>")) {

			// act

			var thrown = catchThrowable(() -> verify(server.getUrl().replace("http://", ""), TIMEOUT));

			// assert

			assertThat(thrown).isInstanceOf(StatusRuntimeException.class);
		}
	}

	@Test
	public void shouldPassOnAnyOtherException() {

		// arrange

		var failure = new IllegalStateException("channel is broken");
		var brokenChannel = mock(Channel.class);

		when(brokenChannel.newCall(any(), any())).thenThrow(failure);

		// act

		var thrown = catchThrowable(() -> GcpCloudTasksUtils.verifyLocation(GcpCloudTasksUtils.createStub(brokenChannel, null), PATH, TIMEOUT));

		// assert

		assertThat(thrown).isSameAs(failure);
	}

	@Test
	public void shouldThrowWhenAParameterIsNull() {

		// arrange

		var stub = GcpCloudTasksUtils.createStub(mock(Channel.class), null);

		// act

		var withoutStub = catchThrowable(() -> GcpCloudTasksUtils.verifyLocation(null, PATH, TIMEOUT));
		var withoutPath = catchThrowable(() -> GcpCloudTasksUtils.verifyLocation(stub, null, TIMEOUT));
		var withoutTimeout = catchThrowable(() -> GcpCloudTasksUtils.verifyLocation(stub, PATH, null));

		// assert

		assertThat(withoutStub).isExactlyInstanceOf(IllegalStateException.class).hasMessage("stub is required");
		assertThat(withoutPath).isExactlyInstanceOf(NullPointerException.class);
		assertThat(withoutTimeout).isExactlyInstanceOf(IllegalStateException.class).hasMessage("timeout is required");
	}
}
