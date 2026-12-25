package io.github.fortunen.kete.unittests.destinations.grpcdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.destinations.grpc.GrpcDestination;
import io.github.fortunen.kete.destinations.grpc.GrpcDestinationConfig;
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

	private ClientCall<?, ?> clientCall;
	private GrpcDestination destination;

	@BeforeEach
	void setUp() {

		var config = mock(GrpcDestinationConfig.class);
		var channelBuilder = OkHttpChannelBuilder.forTarget("localhost:9090").intercept(new ClientInterceptor() {
			@Override
			@SuppressWarnings("unchecked")
			public <TRequest, TResponse> ClientCall<TRequest, TResponse> interceptCall(MethodDescriptor<TRequest, TResponse> method, CallOptions options, Channel next) {
				return (ClientCall<TRequest, TResponse>) clientCall;
			}
		});

		when(config.getChannelBuilder()).thenReturn(channelBuilder);
		when(config.getTimeout()).thenReturn(Duration.ofSeconds(7));
		when(config.getFullMethodName()).thenReturn("events.EventService/Send");

		destination = new GrpcDestination();
		destination.setConfig(config);
	}

	@AfterEach
	void tearDown() {
		destination.close();
	}

	private RecordingClientCall<byte[], byte[]> answer(Status status) {
		var call = new RecordingClientCall<byte[], byte[]>(status, new byte[0]);
		clientCall = call;
		return call;
	}

	@Test
	public void shouldFailWhenServiceIsUnreachable() {

		for (var status : List.of(Status.UNAVAILABLE, Status.DEADLINE_EXCEEDED)) {

			// arrange

			answer(status);

			// act

			var thrown = catchThrowable(() -> destination.doInitialize());

			// assert

			assertThat(thrown).isInstanceOfSatisfying(StatusRuntimeException.class, exception -> assertThat(exception.getStatus().getCode()).isEqualTo(status.getCode()));

			destination.close();
		}
	}

	@Test
	public void shouldAcceptAnyAnswerOfReachableService() {

		for (var status : List.of(Status.OK, Status.INVALID_ARGUMENT, Status.UNIMPLEMENTED)) {

			// arrange

			var call = answer(status);

			// act

			var thrown = catchThrowable(() -> destination.doInitialize());

			// assert

			assertThat(thrown).as(status.toString()).isNull();
			assertThat(call.getRequest()).isEmpty();

			destination.close();
		}
	}

	@Test
	public void shouldPassBytesUnchangedInBothDirections() throws Exception {

		// arrange

		var bytes = "test-body".getBytes(StandardCharsets.UTF_8);
		answer(Status.OK);

		// act

		destination.doInitialize();

		// assert

		var methodDescriptor = destination.getMethodDescriptor();
		assertThat(methodDescriptor.getFullMethodName()).isEqualTo("events.EventService/Send");
		assertThat(methodDescriptor.streamRequest(bytes).readAllBytes()).isEqualTo(bytes);
		assertThat(methodDescriptor.parseResponse(new ByteArrayInputStream(bytes))).isEqualTo(bytes);
	}

	@Test
	public void shouldReportAnAnswerThatCannotBeRead() throws Exception {

		// arrange

		answer(Status.OK);
		destination.doInitialize();
		var stream = mock(InputStream.class);
		var failure = new IOException("connection lost");
		when(stream.readAllBytes()).thenThrow(failure);

		// act

		var thrown = catchThrowable(() -> destination.getMethodDescriptor().parseResponse(stream));

		// assert

		assertThat(thrown).isInstanceOf(RuntimeException.class).hasCause(failure);
	}
}
