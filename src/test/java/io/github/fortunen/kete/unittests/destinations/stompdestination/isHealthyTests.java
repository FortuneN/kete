package io.github.fortunen.kete.unittests.destinations.stompdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import org.apache.activemq.transport.stomp.StompConnection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.destinations.stomp.StompDestination;

public class isHealthyTests {

	private StompDestination destination;

	@BeforeEach
	void setUp() {
		destination = new StompDestination();
		destination.setHeartBeatOutgoingNanos(TimeUnit.SECONDS.toNanos(30));
	}

	@Test
	public void shouldBeHealthyWithinHeartBeatInterval() {

		// arrange

		destination.setLastFrameNanoTime(System.nanoTime());

		// act & assert

		assertThat(destination.isHealthy()).isTrue();
	}

	@Test
	public void shouldBeUnhealthyWhenIdleForLongerThanHeartBeatInterval() {

		// arrange

		destination.setLastFrameNanoTime(System.nanoTime() - TimeUnit.SECONDS.toNanos(31));

		// act & assert

		assertThat(destination.isHealthy()).isFalse();
	}

	@Test
	public void shouldBeHealthyWhenHeartBeatIsDisabled() {

		// arrange

		destination.setHeartBeatOutgoingNanos(0);
		destination.setLastFrameNanoTime(System.nanoTime() - TimeUnit.DAYS.toNanos(1));

		// act & assert

		assertThat(destination.isHealthy()).isTrue();
	}

	@Test
	public void shouldBeHealthyAgainAfterSend() {

		// arrange

		destination.setConnection(mock(StompConnection.class));
		destination.setDestination("/queue/test");
		destination.setCustomHeadersEntrySet(Set.of());
		destination.setLastFrameNanoTime(System.nanoTime() - TimeUnit.SECONDS.toNanos(31));

		// act

		destination.doSend(new EventMessage("test-realm", "evt-001", "test-body".getBytes(StandardCharsets.UTF_8), "LOGIN", "application/json", null, Constants.EVENT, null, null));

		// assert

		assertThat(destination.isHealthy()).isTrue();
	}
}
