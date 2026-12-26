package io.github.fortunen.kete.unittests.destinations.grpcdestination;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.destinations.grpc.GrpcDestination;
import io.github.fortunen.kete.utils.ValidationUtils;
import io.grpc.ManagedChannel;

public class closeTests {

	private GrpcDestination destination;

	@BeforeEach
	void setUp() {
		destination = new GrpcDestination();
	}

	@AfterEach
	void tearDown() {
		ValidationUtils.tryClose(destination, "destination");
	}

	@Test
	public void shouldShutdownChannel() throws Exception {

		// arrange

		var channel = mock(ManagedChannel.class);
		when(channel.shutdown()).thenReturn(channel);
		when(channel.awaitTermination(5, TimeUnit.SECONDS)).thenReturn(true);
		destination.setChannel(channel);

		// act

		destination.close();

		// assert

		verify(channel).shutdown();
		verify(channel).awaitTermination(5, TimeUnit.SECONDS);
	}

	@Test
	public void shouldHandleNullChannel() {

		// arrange

		destination.setChannel(null);

		// act & assert

		assertThatCode(() -> destination.close()).doesNotThrowAnyException();
	}
}
