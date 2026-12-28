package io.github.fortunen.kete.unittests.utils.gcpcloudtasksutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.io.IOException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.google.auth.oauth2.AccessToken;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.cloud.tasks.v2.GetQueueRequest;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.testutils.FakeCloudTasks;
import io.github.fortunen.kete.utils.GcpCloudTasksUtils;
import io.grpc.CallOptions;
import io.grpc.ManagedChannel;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.okhttp.OkHttpChannelBuilder;

public class createStubTests {

	private static final GetQueueRequest REQUEST = GetQueueRequest.newBuilder().setName("projects/p/locations/l/queues/q").build();

	private ManagedChannel channel;

	@AfterEach
	void tearDown() {
		if (channel != null) {
			channel.shutdownNow();
		}
	}

	private void openPlaintextChannel(String target) {
		channel = OkHttpChannelBuilder.forTarget(target).usePlaintext().build();
	}

	private GoogleCredentials createCredentials() {
		return GoogleCredentials.create(new AccessToken("secret-token", null));
	}

	@Test
	public void shouldUseTheChannelWithoutCredentials() {

		// arrange

		openPlaintextChannel("127.0.0.1:1");

		// act

		var result = GcpCloudTasksUtils.createStub(channel, null);

		// assert

		assertThat(result.getChannel()).isSameAs(channel);
		assertThat(result.getCallOptions().getCredentials()).isNull();
		assertThat(result.getCallOptions().getDeadline()).isEqualTo(CallOptions.DEFAULT.getDeadline());
	}

	@Test
	public void shouldSendNoTokenWithoutCredentials() throws Exception {

		// arrange

		try (var server = new FakeCloudTasks(Status.OK)) {

			openPlaintextChannel(server.getTarget());

			// act

			GcpCloudTasksUtils.createStub(channel, null).getQueue(REQUEST);

			// assert

			assertThat(server.getRequests()).containsExactly(REQUEST);
			assertThat(server.getHeader("authorization")).containsExactly((String) null);
		}
	}

	@Test
	public void shouldSendTheTokenOfTheCredentialsOverTls() throws Exception {

		// arrange

		var tls = TlsMaterial.builder().withEnabled(true).withServerHostNames(new String[] { "127.0.0.1" }).build();

		try (var server = new FakeCloudTasks(tls, Status.OK)) {

			channel = OkHttpChannelBuilder.forTarget(server.getTarget()).sslSocketFactory(tls.getKeyStoreAndTrustStoreSSLContext().getSocketFactory()).build();

			// act

			GcpCloudTasksUtils.createStub(channel, createCredentials()).getQueue(REQUEST);

			// assert

			assertThat(server.getRequests()).containsExactly(REQUEST);
			assertThat(server.getHeader("authorization")).containsExactly("Bearer secret-token");
		}
	}

	@Test
	public void shouldNotRevealTheTokenOnAPlaintextChannel() throws Exception {

		// arrange

		try (var server = new FakeCloudTasks(Status.OK)) {

			openPlaintextChannel(server.getTarget());

			// act

			var thrown = catchThrowable(() -> GcpCloudTasksUtils.createStub(channel, createCredentials()).getQueue(REQUEST));

			// assert

			assertThat(thrown).isInstanceOfSatisfying(StatusRuntimeException.class, exception -> assertThat(exception.getStatus().getCode()).isEqualTo(Status.Code.UNAUTHENTICATED));
			assertThat(server.getRequests()).isEmpty();
		}
	}

	@Test
	public void shouldFailWhenThereIsNoTokenToGet() throws Exception {

		// arrange

		var failure = new IOException("token endpoint does not answer");
		var tls = TlsMaterial.builder().withEnabled(true).withServerHostNames(new String[] { "127.0.0.1" }).build();
		var credentials = new GoogleCredentials() {

			private static final long serialVersionUID = 1L;

			@Override
			public AccessToken refreshAccessToken() throws IOException {
				throw failure;
			}
		};

		try (var server = new FakeCloudTasks(tls, Status.OK)) {

			channel = OkHttpChannelBuilder.forTarget(server.getTarget()).sslSocketFactory(tls.getKeyStoreAndTrustStoreSSLContext().getSocketFactory()).build();

			// act

			var thrown = catchThrowable(() -> GcpCloudTasksUtils.createStub(channel, credentials).getQueue(REQUEST));

			// assert

			assertThat(thrown).isInstanceOf(StatusRuntimeException.class).hasRootCause(failure);
			assertThat(server.getRequests()).isEmpty();
		}
	}

	@Test
	public void shouldThrowWhenTheChannelIsNull() {

		// act

		var thrown = catchThrowable(() -> GcpCloudTasksUtils.createStub(null, null));

		// assert

		assertThat(thrown).isExactlyInstanceOf(NullPointerException.class).hasMessageContaining("channel");
	}
}
