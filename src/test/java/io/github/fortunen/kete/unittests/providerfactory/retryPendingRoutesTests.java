package io.github.fortunen.kete.unittests.providerfactory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import org.apache.commons.pool2.impl.GenericObjectPool;
import org.junit.jupiter.api.Test;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.models.KeycloakTransactionManager;

import io.github.fortunen.kete.Configuration;
import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.Matcher;
import io.github.fortunen.kete.ProviderFactory;
import io.github.fortunen.kete.Route;
import io.github.fortunen.kete.Serializer;
import io.github.fortunen.kete.SerializerRoutes;
import io.github.fortunen.kete.utils.MetricsUtils;

class retryPendingRoutesTests extends TestBase {

	@Test
	@SuppressWarnings("unchecked")
	void shouldActivateRouteOnceItsDestinationComesUp() throws Exception {

		// arrange

		var factory = new ProviderFactory();
		factory.setConfiguration(new Configuration());

		var serializer = mock(Serializer.class);
		var route = mock(Route.class);
		when(route.getName()).thenReturn("late-route");
		when(route.getSerializer()).thenReturn(serializer);
		when(route.getSerializerKind()).thenReturn("json");
		when(route.getDestinationKind()).thenReturn("http");
		when(route.getRealmMatchers()).thenReturn(new Matcher[0]);
		when(route.getEventMatchers()).thenReturn(new Matcher[0]);
		when(route.getInFlight()).thenReturn(new AtomicInteger());
		when(route.getDestinationPool()).thenReturn(mock(GenericObjectPool.class));
		doThrow(new RuntimeException("still down")).doNothing().when(route).initializeDestinations();

		factory.getPendingRoutes().add(route);

		// act - first attempt fails

		factory.retryPendingRoutes();

		// assert

		assertThat(factory.getPendingRoutes()).containsExactly(route);
		assertThat(factory.getSerializersWithRoutes()).isNull();
		verify(route).resetDestinations();

		// act - second attempt succeeds

		factory.retryPendingRoutes();

		// assert

		assertThat(factory.getPendingRoutes()).isEmpty();
		assertThat(factory.getSerializersWithRoutes()).hasSize(1);
		assertThat(factory.getSerializersWithRoutes()[0].serializer()).isSameAs(serializer);
		assertThat(factory.getSerializersWithRoutes()[0].routes()).containsExactly(route);

		// cleanup

		factory.close();
	}

	@Test
	@SuppressWarnings("unchecked")
	void shouldJoinExistingSerializerGroupWhenRouteComesUp() throws Exception {

		// arrange

		var factory = new ProviderFactory();
		factory.setConfiguration(new Configuration());

		var serializer = mock(Serializer.class);
		var existingRoute = mock(Route.class);
		factory.setSerializersWithRoutes(new SerializerRoutes[] { new SerializerRoutes(serializer, List.of(existingRoute)) });

		var route = mock(Route.class);
		when(route.getName()).thenReturn("late-route");
		when(route.getSerializer()).thenReturn(serializer);
		when(route.getRealmMatchers()).thenReturn(new Matcher[0]);
		when(route.getEventMatchers()).thenReturn(new Matcher[0]);
		when(route.getInFlight()).thenReturn(new AtomicInteger());
		when(route.getDestinationPool()).thenReturn(mock(GenericObjectPool.class));

		factory.getPendingRoutes().add(route);

		// act

		factory.retryPendingRoutes();

		// assert

		assertThat(factory.getPendingRoutes()).isEmpty();
		assertThat(factory.getSerializersWithRoutes()).hasSize(1);
		assertThat(factory.getSerializersWithRoutes()[0].routes()).containsExactly(existingRoute, route);

		// cleanup

		factory.close();
	}

	@Test
	void shouldNotTouchSendPathWhileRouteStaysDown() {

		// arrange

		var factory = new ProviderFactory();
		factory.setConfiguration(new Configuration());

		var route = mock(Route.class);
		when(route.getName()).thenReturn("down-route");
		doThrow(new RuntimeException("still down")).when(route).initializeDestinations();
		factory.getPendingRoutes().add(route);

		var untouched = new SerializerRoutes[] { new SerializerRoutes(mock(Serializer.class), List.of(mock(Route.class))) };
		factory.setSerializersWithRoutes(untouched);

		// act

		factory.retryPendingRoutes();

		// assert

		assertThat(factory.getPendingRoutes()).containsExactly(route);
		assertThat(factory.getSerializersWithRoutes()).isSameAs(untouched);

		// cleanup

		factory.close();
	}

	@Test
	void shouldPublishMetricsOfRouteThatComesUp() {

		// arrange

		MetricsUtils.configure(true);
		factory.getUnrecoverableRoutes().set(1);
		factory.setSerializersWithRoutes(new SerializerRoutes[] { new SerializerRoutes(mock(Serializer.class), List.of(mock(Route.class))) });

		var lateRoute = createRoute("late-route", mock(Serializer.class));
		when(lateRoute.getDestinationPool().getNumIdle()).thenReturn(4);
		when(lateRoute.getInFlight()).thenReturn(new AtomicInteger(6));
		var downRoute = createRoute("down-route", mock(Serializer.class));
		doThrow(new IllegalStateException("connection refused")).when(downRoute).initializeDestinations();
		factory.getPendingRoutes().addAll(List.of(lateRoute, downRoute));

		// act

		factory.retryPendingRoutes();

		// assert

		assertThat(getGauge(".routes.active")).isEqualTo(2);
		assertThat(getGauge(".routes.failed")).isEqualTo(2);
		assertThat(getGauge(".pool.idle", "route", "late-route")).isEqualTo(4);
		assertThat(getGauge(".events.inflight", "route", "late-route")).isEqualTo(6);
	}

	@Test
	void shouldRegisterRealmsOfRouteThatComesUp() {

		// arrange

		var acceptedRealm = createRealm("master", "jboss-logging");
		var otherRealm = createRealm("other-realm", "jboss-logging");
		var session = createSession(acceptedRealm, otherRealm);
		when(session.getTransactionManager()).thenReturn(mock(KeycloakTransactionManager.class));
		var sessionFactory = mock(KeycloakSessionFactory.class);
		when(sessionFactory.create()).thenReturn(session);
		factory.postInit(sessionFactory);
		factory.getPendingRoutes().add(createRoute("late-route", mock(Serializer.class)));

		// act

		factory.retryPendingRoutes();

		// assert

		verify(acceptedRealm).setEventsEnabled(true);
		verify(acceptedRealm).setEventsListeners(Set.of("jboss-logging", Constants.ID));
		verify(otherRealm, never()).setEventsEnabled(true);
	}
}
