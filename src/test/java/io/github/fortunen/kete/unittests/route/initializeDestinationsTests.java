package io.github.fortunen.kete.unittests.route;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.Destination;
import io.github.fortunen.kete.DestinationConfig;
import io.github.fortunen.kete.Route;
import io.github.fortunen.kete.utils.DestinationUtils;

/**
 * Eviction runs keep the pool filled and so open connections of their own. One that starts
 * during a slow first attempt makes closing the pool wait for it, and Keycloak's start with it.
 */
public class initializeDestinationsTests extends TestBase {

	@Test
	public void shouldStartEvictionRunsAfterFirstConnection() {

		// arrange

		var destination = mock(Destination.class);
		when(destination.isHealthy()).thenReturn(true);
		var intervalWhileConnecting = new AtomicReference<Duration>();

		route = new Route();
		route.setDestinationConfig(new TestDestinationConfig());

		doAnswer(invocation -> {
			intervalWhileConnecting.set(route.getDestinationPool().getDurationBetweenEvictionRuns());
			return null;
		}).when(destination).initialize();

		// act

		initializeDestinationsWith(destination);

		// assert

		assertThat(intervalWhileConnecting.get()).isNegative();
		assertThat(route.getDestinationPool().getDurationBetweenEvictionRuns()).isEqualTo(Duration.ofSeconds(60));
	}

	@Test
	public void shouldNotStartEvictionRunsWhenFirstConnectionFails() {

		// arrange

		var destination = mock(Destination.class);
		doThrow(new IllegalStateException("unreachable")).when(destination).initialize();

		route = new Route();
		route.setDestinationConfig(new TestDestinationConfig());

		// act

		var thrown = catchThrowable(() -> initializeDestinationsWith(destination));

		// assert

		assertThat(thrown).hasMessage("unreachable");
		assertThat(route.getDestinationPool().getDurationBetweenEvictionRuns()).isNegative();
	}

	private void initializeDestinationsWith(Destination<?> destination) {
		try (var destinationUtils = mockStatic(DestinationUtils.class)) {
			destinationUtils.when(() -> DestinationUtils.createDestination(route.getDestinationConfig())).thenReturn(destination);
			route.initializeDestinations();
		}
	}

	private static class TestDestinationConfig extends DestinationConfig {

		@Override
		protected void doInitialize() {
			// No-op for testing
		}
	}
}
