package io.github.fortunen.kete.unittests.providerfactory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.apache.commons.pool2.impl.GenericObjectPool;
import org.junit.jupiter.api.Test;
import org.keycloak.events.Event;
import org.keycloak.events.admin.AdminEvent;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmProvider;

import io.github.fortunen.kete.Configuration;
import io.github.fortunen.kete.Matcher;
import io.github.fortunen.kete.ProviderFactory;
import io.github.fortunen.kete.Route;
import io.github.fortunen.kete.Serializer;
import io.github.fortunen.kete.utils.ConfigurationUtils;

class runWithParallelRoutesTests {

	private static final int ROUNDS = 200;
	private static final int ROUTES = 4;

	@Test
	void shouldKeepEveryRouteWhenRoutesWithOneSerializerComeUpTogether() {

		// arrange

		var session = mock(KeycloakSession.class);
		var realmProvider = mock(RealmProvider.class);
		when(session.realms()).thenReturn(realmProvider);
		when(realmProvider.getRealmsStream()).thenAnswer(invocation -> Stream.empty());

		var serializer = new MeetingSerializer();
		var routes = IntStream.range(0, ROUTES).mapToObj(index -> createRoute("route-" + index, serializer)).toArray(Route[]::new);
		var configuration = new Configuration();
		configuration.setRoutes(routes);
		configuration.setSupportTheProject(false);

		try (var configurationUtils = mockStatic(ConfigurationUtils.class)) {

			configurationUtils.when(() -> ConfigurationUtils.createConfiguration(any(), any())).thenReturn(configuration);

			for (var round = 0; round < ROUNDS; round++) {

				serializer.arrived.set(0);
				var factory = new ProviderFactory();

				// act

				factory.run(session);

				// assert

				assertThat(factory.getPendingRoutes()).isEmpty();
				assertThat(factory.getSerializersWithRoutes()).hasSize(1);
				assertThat(factory.getSerializersWithRoutes()[0].routes()).containsExactlyInAnyOrder(routes);

				// cleanup

				factory.close();
			}
		}
	}

	@SuppressWarnings("unchecked")
	private Route createRoute(String name, Serializer serializer) {

		var route = mock(Route.class);
		when(route.getName()).thenReturn(name);
		when(route.getRealmMatchers()).thenReturn(new Matcher[0]);
		when(route.getEventMatchers()).thenReturn(new Matcher[0]);
		when(route.getInFlight()).thenReturn(new AtomicInteger());
		when(route.getDestinationPool()).thenReturn(mock(GenericObjectPool.class));
		when(route.getSerializer()).thenReturn(serializer);

		return route;
	}

	// looking up the serializer is a route's last step before it joins the others: hold every route there until all have arrived

	private static class MeetingSerializer extends Serializer {

		private final AtomicInteger arrived = new AtomicInteger();

		@Override
		public int hashCode() {

			var deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
			arrived.incrementAndGet();

			while (arrived.get() < ROUTES && System.nanoTime() < deadline) {
				Thread.yield();
			}

			return 1;
		}

		@Override
		public byte[] serialize(Event event) {
			return new byte[0];
		}

		@Override
		public byte[] serialize(AdminEvent adminEvent) {
			return new byte[0];
		}
	}
}
