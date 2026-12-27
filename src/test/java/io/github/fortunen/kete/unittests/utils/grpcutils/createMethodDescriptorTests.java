package io.github.fortunen.kete.unittests.utils.grpcutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.GrpcUtils;
import io.grpc.MethodDescriptor;

public class createMethodDescriptorTests {

	private static final byte[] BYTES = { 0, 1, -1, 127, -128, 10, 13 };

	@Test
	public void shouldDescribeACallWithOneRequestAndOneAnswer() {

		// act

		var methodDescriptor = GrpcUtils.createMethodDescriptor("events.v1.EventService/Send");

		// assert

		assertThat(methodDescriptor.getFullMethodName()).isEqualTo("events.v1.EventService/Send");
		assertThat(methodDescriptor.getServiceName()).isEqualTo("events.v1.EventService");
		assertThat(methodDescriptor.getBareMethodName()).isEqualTo("Send");
		assertThat(methodDescriptor.getType()).isEqualTo(MethodDescriptor.MethodType.UNARY);
	}

	@Test
	public void shouldPassBytesUnchangedInBothDirections() throws Exception {

		// arrange

		var methodDescriptor = GrpcUtils.createMethodDescriptor("events.EventService/Send");

		for (var bytes : new byte[][] { BYTES, new byte[0] }) {

			// act

			var streamedRequest = methodDescriptor.streamRequest(bytes).readAllBytes();
			var parsedRequest = methodDescriptor.parseRequest(new ByteArrayInputStream(bytes));
			var streamedResponse = methodDescriptor.streamResponse(bytes).readAllBytes();
			var parsedResponse = methodDescriptor.parseResponse(new ByteArrayInputStream(bytes));

			// assert

			assertThat(streamedRequest).containsExactly(bytes);
			assertThat(parsedRequest).containsExactly(bytes);
			assertThat(streamedResponse).containsExactly(bytes);
			assertThat(parsedResponse).containsExactly(bytes);
		}
	}

	@Test
	public void shouldReportAnAnswerThatCannotBeRead() throws Exception {

		// arrange

		var stream = mock(InputStream.class);
		var failure = new IOException("connection lost");
		when(stream.readAllBytes()).thenThrow(failure);

		// act

		var thrown = catchThrowable(() -> GrpcUtils.createMethodDescriptor("events.EventService/Send").parseResponse(stream));

		// assert

		assertThat(thrown).isInstanceOf(RuntimeException.class).hasCause(failure);
	}

	@Test
	public void shouldThrowWhenFullMethodNameNull() {

		// act

		var thrown = catchThrowable(() -> GrpcUtils.createMethodDescriptor(null));

		// assert

		assertThat(thrown).isInstanceOf(NullPointerException.class);
	}
}
