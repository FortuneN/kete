package io.github.fortunen.kete.unittests.utils.grpcutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.testutils.RecordingGrpcServer;
import io.github.fortunen.kete.utils.GrpcUtils;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.okhttp.OkHttpChannelBuilder;

public class configureChannelBuilderTests {

	private static final byte[] ANSWER = { 1, 2, 3 };

	private static TlsMaterial createTls() {
		return TlsMaterial.builder().withEnabled(true).withServerHostNames(new String[] { "127.0.0.1" }).build();
	}

	private static byte[] call(OkHttpChannelBuilder channelBuilder) {

		var channel = channelBuilder.build();

		try {
			return GrpcUtils.call(channel, GrpcUtils.createMethodDescriptor("events.EventService/Send"), Duration.ofSeconds(5), new byte[] { 4 });
		} finally {
			channel.shutdownNow();
		}
	}

	private static Status.Code findStatus(OkHttpChannelBuilder channelBuilder) {
		return Status.fromThrowable(catchThrowable(() -> call(channelBuilder))).getCode();
	}

	@Test
	public void shouldConnectInPlainText() throws Exception {

		// arrange

		try (var server = new RecordingGrpcServer(Status.OK, ANSWER)) {

			var channelBuilder = OkHttpChannelBuilder.forAddress("127.0.0.1", server.getPort());

			// act

			var configured = GrpcUtils.configureChannelBuilder(channelBuilder, true, TlsMaterial.builder().build());

			// assert

			assertThat(configured).isSameAs(channelBuilder);
			assertThat(call(configured)).containsExactly(ANSWER);
		}
	}

	@Test
	public void shouldPreferPlainTextToTls() throws Exception {

		// arrange

		try (var server = new RecordingGrpcServer(Status.OK, ANSWER)) {

			var channelBuilder = OkHttpChannelBuilder.forAddress("127.0.0.1", server.getPort());

			// act

			var configured = GrpcUtils.configureChannelBuilder(channelBuilder, true, TlsMaterial.builder().withEnabled(true).build());

			// assert

			assertThat(call(configured)).containsExactly(ANSWER);
		}
	}

	@Test
	public void shouldTrustTheCertificatesOfTheTlsMaterial() throws Exception {

		// arrange

		var tls = createTls();

		try (var server = new RecordingGrpcServer(Status.OK, ANSWER, tls.getServerKeyStoreSSLContext())) {

			var channelBuilder = OkHttpChannelBuilder.forAddress("127.0.0.1", server.getPort());

			// act

			var configured = GrpcUtils.configureChannelBuilder(channelBuilder, false, tls);

			// assert

			assertThat(configured).isSameAs(channelBuilder);
			assertThat(call(configured)).containsExactly(ANSWER);
		}
	}

	@Test
	public void shouldNotTrustAnUnknownCertificate() throws Exception {

		// arrange

		try (var server = new RecordingGrpcServer(Status.OK, ANSWER, createTls().getServerKeyStoreSSLContext())) {

			// act

			var configured = GrpcUtils.configureChannelBuilder(OkHttpChannelBuilder.forAddress("127.0.0.1", server.getPort()), false, TlsMaterial.builder().withEnabled(true).build());

			// assert

			assertThat(findStatus(configured)).isEqualTo(Status.Code.UNAVAILABLE);
			assertThat(server.getCallCount()).isZero();
		}
	}

	@Test
	public void shouldNotFallBackToPlainTextWhenNeitherIsConfigured() throws Exception {

		// arrange

		try (var server = new RecordingGrpcServer(Status.OK, ANSWER)) {

			// act

			var configured = GrpcUtils.configureChannelBuilder(OkHttpChannelBuilder.forAddress("127.0.0.1", server.getPort()), false, TlsMaterial.builder().build());

			// assert - the library uses TLS with the certificates of the system

			assertThat(findStatus(configured)).isEqualTo(Status.Code.UNAVAILABLE);
			assertThat(server.getCallCount()).isZero();
		}
	}

	@Test
	public void shouldThrowWhenChannelBuilderNull() {

		// act

		var thrown = catchThrowable(() -> GrpcUtils.configureChannelBuilder(null, true, TlsMaterial.builder().build()));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("channelBuilder is required");
	}

	@Test
	public void shouldThrowWhenTlsNull() {

		// act

		var thrown = catchThrowable(() -> GrpcUtils.configureChannelBuilder(OkHttpChannelBuilder.forAddress("127.0.0.1", 1), true, null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("tls is required");
	}

	@Test
	public void shouldFailTheCallAndNotTheConfigurationWhenTheServerIsGone() throws Exception {

		// arrange

		var server = new RecordingGrpcServer(Status.OK, ANSWER);
		var configured = GrpcUtils.configureChannelBuilder(OkHttpChannelBuilder.forAddress("127.0.0.1", server.getPort()), true, TlsMaterial.builder().build());
		server.close();

		// act

		var thrown = catchThrowable(() -> call(configured));

		// assert

		assertThat(thrown).isInstanceOf(StatusRuntimeException.class);
		assertThat(Status.fromThrowable(thrown).getCode()).isEqualTo(Status.Code.UNAVAILABLE);
	}
}
