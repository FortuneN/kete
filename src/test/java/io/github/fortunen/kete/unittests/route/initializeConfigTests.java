package io.github.fortunen.kete.unittests.route;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;

import org.apache.commons.pool2.impl.GenericObjectPool;
import org.junit.jupiter.api.Test;
import org.keycloak.models.KeycloakSession;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.Destination;
import io.github.fortunen.kete.DestinationConfig;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.Route;
import io.github.fortunen.kete.Serializer;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;

@SuppressWarnings("unchecked")
public class initializeConfigTests extends TestBase {

	@Test
	public void shouldCountRetriesPerRoute() throws Exception {

		// arrange

		enableMetrics();
		var destination = createRouteWithDestinationThatFailsTwice();
		route.setName("test-route");
		var message = mock(EventMessage.class);

		// act

		route.initializeConfig(mock(KeycloakSession.class));

		// assert

		route.send(message);

		verify(destination, times(3)).send(message);
		assertThat(meterRegistry.get(Constants.ID + ".retries.total").tag("route", "test-route").counter().count()).isEqualTo(2);
	}

	@Test
	public void shouldNotCountRetriesOfRouteWithoutName() throws Exception {

		// arrange

		enableMetrics();
		var destination = createRouteWithDestinationThatFailsTwice();
		var message = mock(EventMessage.class);

		// act

		route.initializeConfig(mock(KeycloakSession.class));

		// assert

		route.send(message);

		verify(destination, times(3)).send(message);
		assertThat(meterRegistry.find(Constants.ID + ".retries.total").counter()).isNull();
	}

	private Destination<?> createRouteWithDestinationThatFailsTwice() throws Exception {

		var destination = mock(Destination.class);
		doThrow(new IllegalStateException("connection reset")).doThrow(new IllegalStateException("connection reset")).doNothing().when(destination).send(any());
		var pool = mock(GenericObjectPool.class);
		when(pool.borrowObject()).thenReturn(destination);

		route = new Route();
		route.setSerializer(mock(Serializer.class));
		route.setDestinationConfig(mock(DestinationConfig.class));
		route.setDestinationPool(pool);
		route.setRetry(Retry.of("test-route", RetryConfig.custom().maxAttempts(3).waitDuration(Duration.ofMillis(1)).build()));

		return destination;
	}
}
