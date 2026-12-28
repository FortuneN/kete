package io.github.fortunen.kete.unittests.utils.grpcutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.testutils.RecordingClientCall;
import io.github.fortunen.kete.testutils.RecordingGrpcServer;
import io.github.fortunen.kete.testutils.SilentServer;
import io.github.fortunen.kete.utils.GrpcUtils;
import io.grpc.Channel;
import io.grpc.MethodDescriptor;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.okhttp.OkHttpChannelBuilder;

public class verifyConnectionTests {

	private static final Duration TIMEOUT = Duration.ofSeconds(5);
	private static final MethodDescriptor<byte[], byte[]> METHOD = GrpcUtils.createMethodDescriptor("events.EventService/Send");

	private static Channel createChannel(RecordingClientCall<byte[], byte[]> call) {

		var channel = mock(Channel.class);

		when(channel.newCall(any(MethodDescriptor.class), any())).thenAnswer(invocation -> call);

		return channel;
	}

	@Test
	public void shouldCallTheMethodWithAnEmptyRequest() throws Exception {

		// arrange

		try (var server = new RecordingGrpcServer(Status.OK, new byte[0])) {

			var channel = OkHttpChannelBuilder.forAddress("127.0.0.1", server.getPort()).usePlaintext().build();

			// act

			GrpcUtils.verifyConnection(channel, METHOD, TIMEOUT);

			// assert

			var call = server.takeCall();
			assertThat(call.method()).isEqualTo("events.EventService/Send");
			assertThat(call.request()).isEmpty();
			assertThat(server.getCallCount()).isZero();
			channel.shutdownNow();
		}
	}

	@Test
	public void shouldFailOnlyWhenTheServerCannotBeReached() {

		for (var code : Status.Code.values()) {

			// arrange

			var channel = createChannel(new RecordingClientCall<>(code.toStatus().withDescription("because"), new byte[0]));

			// act

			var thrown = catchThrowable(() -> GrpcUtils.verifyConnection(channel, METHOD, TIMEOUT));

			// assert

			if (code == Status.Code.UNAVAILABLE || code == Status.Code.DEADLINE_EXCEEDED) {
				assertThat(thrown).isInstanceOf(StatusRuntimeException.class).hasMessage(code + ": because");
			} else {
				assertThat(thrown).as(code.toString()).isNull();
			}
		}
	}

	@Test
	public void shouldGiveUpOnAServerThatNeverAnswers() throws Exception {

		// arrange

		try (var server = new SilentServer()) {

			var channel = OkHttpChannelBuilder.forAddress("127.0.0.1", server.getPort()).usePlaintext().build();

			// act

			var thrown = catchThrowable(() -> GrpcUtils.verifyConnection(channel, METHOD, Duration.ofSeconds(1)));

			// assert

			assertThat(thrown).isInstanceOf(StatusRuntimeException.class);
			assertThat(Status.fromThrowable(thrown).getCode()).isEqualTo(Status.Code.DEADLINE_EXCEEDED);
			channel.shutdownNow();
		}
	}

	@Test
	public void shouldPassOnAnyOtherFailure() {

		// arrange

		var channel = mock(Channel.class);
		var failure = new IllegalStateException("the channel is broken");
		when(channel.newCall(any(MethodDescriptor.class), any())).thenThrow(failure);

		// act

		var thrown = catchThrowable(() -> GrpcUtils.verifyConnection(channel, METHOD, TIMEOUT));

		// assert

		assertThat(thrown).isSameAs(failure);
	}

	@Test
	public void shouldThrowWhenChannelNull() {

		// act

		var thrown = catchThrowable(() -> GrpcUtils.verifyConnection(null, METHOD, TIMEOUT));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("channel is required");
	}

	@Test
	public void shouldThrowWhenTimeoutNull() {

		// act

		var thrown = catchThrowable(() -> GrpcUtils.verifyConnection(mock(Channel.class), METHOD, null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("timeout is required");
	}
}
