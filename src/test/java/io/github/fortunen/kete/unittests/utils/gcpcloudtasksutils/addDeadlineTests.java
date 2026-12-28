package io.github.fortunen.kete.unittests.utils.gcpcloudtasksutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import com.google.auth.oauth2.AccessToken;
import com.google.auth.oauth2.GoogleCredentials;

import io.github.fortunen.kete.utils.GcpCloudTasksUtils;
import io.grpc.Channel;

public class addDeadlineTests {

	private final Channel channel = mock(Channel.class);

	@Test
	public void shouldLimitCallsToTheTimeout() {

		// arrange

		var stub = GcpCloudTasksUtils.createStub(channel, null);

		// act

		var result = GcpCloudTasksUtils.addDeadline(stub, Duration.ofMinutes(10));

		// assert

		assertThat(result.getCallOptions().getDeadline().timeRemaining(TimeUnit.SECONDS)).isBetween(540L, 600L);
	}

	@Test
	public void shouldNotChangeTheGivenStub() {

		// arrange

		var stub = GcpCloudTasksUtils.createStub(channel, GoogleCredentials.create(new AccessToken("secret-token", null)));

		// act

		var result = GcpCloudTasksUtils.addDeadline(stub, Duration.ofSeconds(10));

		// assert

		assertThat(stub.getCallOptions().getDeadline()).isNull();
		assertThat(result.getChannel()).isSameAs(channel);
		assertThat(result.getCallOptions().getCredentials()).isNotNull().isSameAs(stub.getCallOptions().getCredentials());
	}

	@Test
	public void shouldThrowWhenTheStubIsNull() {

		// act

		var thrown = catchThrowable(() -> GcpCloudTasksUtils.addDeadline(null, Duration.ofSeconds(10)));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("stub is required");
	}

	@Test
	public void shouldThrowWhenTheTimeoutIsNull() {

		// arrange

		var stub = GcpCloudTasksUtils.createStub(channel, null);

		// act

		var thrown = catchThrowable(() -> GcpCloudTasksUtils.addDeadline(stub, null));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("timeout is required");
	}
}
