package io.github.fortunen.kete.unittests.route;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.HashMap;
import java.util.concurrent.atomic.AtomicReference;

import org.apache.commons.configuration2.MapConfiguration;
import org.apache.commons.pool2.impl.GenericObjectPool;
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

	@Test
	public void shouldKeepFirstConnectionForFirstEvent() {

		// arrange

		var destination = mock(Destination.class);
		when(destination.isHealthy()).thenReturn(true);

		route = new Route();
		route.setDestinationConfig(new TestDestinationConfig());

		// act

		initializeDestinationsWith(destination);

		// assert

		assertThat(route.getDestinationPool().getNumIdle()).isEqualTo(1);
		assertThat(route.getDestinationPool().getNumActive()).isZero();
		verify(destination, never()).close();
	}

	@Test
	public void shouldApplyConfiguredPoolSettings() {

		// arrange

		var map = new HashMap<String, Object>();
		map.put("kind", "test");
		map.put("pool.lifo", "false");
		map.put("pool.min-idle", "2");
		map.put("pool.max-idle", "3");
		map.put("pool.max-total", "4");
		map.put("pool.fairness", "true");
		map.put("pool.max-wait-seconds", "5");
		map.put("pool.block-when-exhausted", "false");
		map.put("pool.num-tests-per-eviction-run", "6");
		map.put("pool.min-evictable-idle-time-seconds", "7");
		map.put("pool.soft-min-evictable-idle-time-seconds", "8");
		map.put("pool.time-between-eviction-runs-seconds", "3600");

		var destinationConfig = new TestDestinationConfig();
		destinationConfig.setConfiguration(new MapConfiguration(map));
		destinationConfig.initialize();

		var destination = mock(Destination.class);
		when(destination.isHealthy()).thenReturn(true);

		route = new Route();
		route.setDestinationConfig(destinationConfig);

		// act

		initializeDestinationsWith(destination);

		// assert

		var pool = route.getDestinationPool();
		assertThat(pool.getLifo()).isFalse();
		assertThat(pool.getMinIdle()).isEqualTo(2);
		assertThat(pool.getMaxIdle()).isEqualTo(3);
		assertThat(pool.getMaxTotal()).isEqualTo(4);
		assertThat(pool.getFairness()).isTrue();
		assertThat(pool.getMaxWaitDuration()).isEqualTo(Duration.ofSeconds(5));
		assertThat(pool.getBlockWhenExhausted()).isFalse();
		assertThat(pool.getNumTestsPerEvictionRun()).isEqualTo(6);
		assertThat(pool.getMinEvictableIdleDuration()).isEqualTo(Duration.ofSeconds(7));
		assertThat(pool.getSoftMinEvictableIdleDuration()).isEqualTo(Duration.ofSeconds(8));
		assertThat(pool.getDurationBetweenEvictionRuns()).isEqualTo(Duration.ofHours(1));
	}

	@Test
	public void shouldCheckHealthOfDestinationsByDefault() {

		// arrange

		var destination = mock(Destination.class);
		when(destination.isHealthy()).thenReturn(true);

		route = new Route();
		route.setDestinationConfig(new TestDestinationConfig());

		// act

		initializeDestinationsWith(destination);

		// assert

		var pool = route.getDestinationPool();
		assertThat(pool.getTestOnCreate()).isTrue();
		assertThat(pool.getTestOnBorrow()).isTrue();
		assertThat(pool.getTestOnReturn()).isTrue();
		assertThat(pool.getTestWhileIdle()).isTrue();
	}

	@Test
	@SuppressWarnings("unchecked")
	public void shouldDiscardFirstConnectionThatCannotBeReturned() throws Exception {

		// arrange

		var destination = mock(Destination.class);
		var pool = mock(GenericObjectPool.class);
		when(pool.borrowObject()).thenReturn(destination);
		doThrow(new IllegalStateException("pool is closed")).when(pool).returnObject(destination);

		route = new Route();
		route.setDestinationConfig(new TestDestinationConfig());
		route.setDestinationPool(pool);

		// act

		var thrown = catchThrowable(() -> route.initializeDestinations());

		// assert

		assertThat(thrown).hasMessage("pool is closed");
		verify(pool).invalidateObject(destination);
	}

	@Test
	@SuppressWarnings("unchecked")
	public void shouldHaveNothingToDiscardWhenConnectingFails() throws Exception {

		// arrange

		var pool = mock(GenericObjectPool.class);
		when(pool.borrowObject()).thenThrow(new IllegalStateException("unreachable"));

		route = new Route();
		route.setDestinationConfig(new TestDestinationConfig());
		route.setDestinationPool(pool);

		// act

		var thrown = catchThrowable(() -> route.initializeDestinations());

		// assert

		assertThat(thrown).hasMessage("unreachable");
		verify(pool, never()).invalidateObject(any());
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

	@Test
	@SuppressWarnings("unchecked")
	public void shouldReportTheFirstFailureWhenDiscardingFailsToo() throws Exception {

		// arrange

		var destination = mock(Destination.class);
		var pool = mock(GenericObjectPool.class);
		when(pool.borrowObject()).thenReturn(destination);
		doThrow(new IllegalStateException("pool is closed")).when(pool).returnObject(destination);
		doThrow(new IllegalStateException("discard failed")).when(pool).invalidateObject(destination);
		route = new Route();
		route.setDestinationConfig(new TestDestinationConfig());
		route.setDestinationPool(pool);

		// act

		var thrown = catchThrowable(() -> route.initializeDestinations());

		// assert

		assertThat(thrown).hasMessage("pool is closed");
		verify(pool).invalidateObject(destination);
	}
}
