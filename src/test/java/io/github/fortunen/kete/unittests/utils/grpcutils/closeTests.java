package io.github.fortunen.kete.unittests.utils.grpcutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.testutils.RecordingGrpcServer;
import io.github.fortunen.kete.utils.GrpcUtils;
import io.grpc.ManagedChannel;
import io.grpc.Status;
import io.grpc.okhttp.OkHttpChannelBuilder;

public class closeTests {

	@Test
	public void shouldEndTheConnection() throws Exception {

		// arrange

		try (var server = new RecordingGrpcServer(Status.OK, new byte[0])) {

			var channel = OkHttpChannelBuilder.forAddress("127.0.0.1", server.getPort()).usePlaintext().build();
			GrpcUtils.call(channel, GrpcUtils.createMethodDescriptor("events.EventService/Send"), Duration.ofSeconds(5), new byte[0]);

			// act

			GrpcUtils.close(channel);

			// assert

			assertThat(channel.isShutdown()).isTrue();
			assertThat(channel.isTerminated()).isTrue();
		}
	}

	@Test
	public void shouldWaitForTheLastCallsForFiveSeconds() throws Exception {

		// arrange

		var channel = mock(ManagedChannel.class);
		when(channel.shutdown()).thenReturn(channel);

		// act

		GrpcUtils.close(channel);

		// assert

		var inOrder = inOrder(channel);
		inOrder.verify(channel).shutdown();
		inOrder.verify(channel).awaitTermination(5, TimeUnit.SECONDS);
		verifyNoMoreInteractions(channel);
	}

	@Test
	public void shouldPassOnAnInterruption() throws Exception {

		// arrange

		var channel = mock(ManagedChannel.class);
		var failure = new InterruptedException("stopped");
		when(channel.shutdown()).thenReturn(channel);
		when(channel.awaitTermination(5, TimeUnit.SECONDS)).thenThrow(failure);

		// act

		var thrown = catchThrowable(() -> GrpcUtils.close(channel));

		// assert

		assertThat(thrown).isSameAs(failure);
	}

	@Test
	public void shouldDoNothingWithoutChannel() {

		// act & assert

		assertThatCode(() -> GrpcUtils.close(null)).doesNotThrowAnyException();
	}
}
