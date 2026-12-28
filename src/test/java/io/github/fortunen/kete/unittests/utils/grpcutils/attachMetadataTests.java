package io.github.fortunen.kete.unittests.utils.grpcutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.testutils.RecordingGrpcServer;
import io.github.fortunen.kete.utils.GrpcUtils;
import io.grpc.Channel;
import io.grpc.Metadata;
import io.grpc.MethodDescriptor;
import io.grpc.Status;
import io.grpc.okhttp.OkHttpChannelBuilder;

public class attachMetadataTests {

	private static final Duration TIMEOUT = Duration.ofSeconds(5);
	private static final Metadata.Key<String> NAME = Metadata.Key.of("x-source", Metadata.ASCII_STRING_MARSHALLER);
	private static final MethodDescriptor<byte[], byte[]> METHOD = GrpcUtils.createMethodDescriptor("events.EventService/Send");

	private static Metadata createMetadata(String value) {

		var metadata = new Metadata();

		metadata.put(NAME, value);

		return metadata;
	}

	@Test
	public void shouldSendTheMetadataWithTheCallsOfTheNewChannelOnly() throws Exception {

		// arrange

		try (var server = new RecordingGrpcServer(Status.OK, new byte[0])) {

			var channel = OkHttpChannelBuilder.forAddress("127.0.0.1", server.getPort()).usePlaintext().build();

			// act

			var first = GrpcUtils.attachMetadata(channel, createMetadata("1"));
			var second = GrpcUtils.attachMetadata(channel, createMetadata("2"));

			// assert - the events of a route share the channel, but not their metadata

			GrpcUtils.call(first, METHOD, TIMEOUT, new byte[0]);
			assertThat(server.takeCall().headerValues("x-source")).containsExactly("1");
			GrpcUtils.call(second, METHOD, TIMEOUT, new byte[0]);
			assertThat(server.takeCall().headerValues("x-source")).containsExactly("2");
			GrpcUtils.call(channel, METHOD, TIMEOUT, new byte[0]);
			assertThat(server.takeCall().headers().containsKey(NAME)).isFalse();
			channel.shutdownNow();
		}
	}

	@Test
	public void shouldThrowWhenChannelNull() {

		// act

		var thrown = catchThrowable(() -> GrpcUtils.attachMetadata(null, new Metadata()));

		// assert

		assertThat(thrown).isInstanceOf(NullPointerException.class);
	}

	@Test
	public void shouldThrowWhenMetadataNull() {

		// act

		var thrown = catchThrowable(() -> GrpcUtils.attachMetadata(mock(Channel.class), null));

		// assert

		assertThat(thrown).isInstanceOf(NullPointerException.class);
	}
}
