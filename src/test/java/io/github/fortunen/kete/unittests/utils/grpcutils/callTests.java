package io.github.fortunen.kete.unittests.utils.grpcutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import io.github.fortunen.kete.testutils.RecordingClientCall;
import io.github.fortunen.kete.testutils.RecordingGrpcServer;
import io.github.fortunen.kete.utils.GrpcUtils;
import io.grpc.CallOptions;
import io.grpc.Channel;
import io.grpc.MethodDescriptor;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.okhttp.OkHttpChannelBuilder;

public class callTests {

	private static final byte[] ANSWER = { 1, -1, 0 };
	private static final byte[] PAYLOAD = { 0, 10, 13, -128, 127 };
	private static final MethodDescriptor<byte[], byte[]> METHOD = GrpcUtils.createMethodDescriptor("events.EventService/Send");

	@Test
	public void shouldSendThePayloadAndReturnTheAnswer() throws Exception {

		// arrange

		try (var server = new RecordingGrpcServer(Status.OK, ANSWER)) {

			var channel = OkHttpChannelBuilder.forAddress("127.0.0.1", server.getPort()).usePlaintext().build();

			// act

			var answer = GrpcUtils.call(channel, METHOD, Duration.ofSeconds(5), PAYLOAD);

			// assert

			var call = server.takeCall();
			assertThat(answer).containsExactly(ANSWER);
			assertThat(call.request()).containsExactly(PAYLOAD);
			assertThat(call.method()).isEqualTo("events.EventService/Send");
			assertThat(server.getCallCount()).isZero();
			channel.shutdownNow();
		}
	}

	@Test
	public void shouldLimitTheCallToTheTimeout() {

		// arrange

		var channel = mock(Channel.class);
		var options = ArgumentCaptor.forClass(CallOptions.class);
		when(channel.newCall(any(MethodDescriptor.class), any())).thenAnswer(invocation -> new RecordingClientCall<>(Status.OK, ANSWER));

		// act

		GrpcUtils.call(channel, METHOD, Duration.ofMinutes(10), PAYLOAD);

		// assert

		verify(channel).newCall(same(METHOD), options.capture());
		assertThat(options.getValue().getDeadline().timeRemaining(TimeUnit.SECONDS)).isBetween(590L, 600L);
	}

	@Test
	public void shouldGiveUpWhenTheServerNeverAnswers() throws Exception {

		// arrange

		try (var server = new RecordingGrpcServer(null, null)) {

			var channel = OkHttpChannelBuilder.forAddress("127.0.0.1", server.getPort()).usePlaintext().build();

			// act

			var thrown = catchThrowable(() -> GrpcUtils.call(channel, METHOD, Duration.ofSeconds(1), PAYLOAD));

			// assert

			assertThat(thrown).isInstanceOf(StatusRuntimeException.class);
			assertThat(Status.fromThrowable(thrown).getCode()).isEqualTo(Status.Code.DEADLINE_EXCEEDED);
			channel.shutdownNow();
		}
	}

	@Test
	public void shouldTellWhyTheServerRefusedTheCall() throws Exception {

		// arrange

		try (var server = new RecordingGrpcServer(Status.PERMISSION_DENIED.withDescription("not for you"), null)) {

			var channel = OkHttpChannelBuilder.forAddress("127.0.0.1", server.getPort()).usePlaintext().build();

			// act

			var thrown = catchThrowable(() -> GrpcUtils.call(channel, METHOD, Duration.ofSeconds(5), PAYLOAD));

			// assert

			assertThat(thrown).isInstanceOf(StatusRuntimeException.class).hasMessage("PERMISSION_DENIED: not for you");
			channel.shutdownNow();
		}
	}

	@Test
	public void shouldThrowWhenChannelNull() {

		// act

		var thrown = catchThrowable(() -> GrpcUtils.call(null, METHOD, Duration.ofSeconds(5), PAYLOAD));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("channel is required");
	}

	@Test
	public void shouldThrowWhenTimeoutNull() {

		// act

		var thrown = catchThrowable(() -> GrpcUtils.call(mock(Channel.class), METHOD, null, PAYLOAD));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("timeout is required");
	}
}
