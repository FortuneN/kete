package io.github.fortunen.kete.unittests.providerfactory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.keycloak.Config.Scope;
import org.keycloak.events.Event;
import org.keycloak.events.EventType;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.RealmProvider;
import org.mockito.ArgumentCaptor;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.ProviderFactory;
import io.github.fortunen.kete.Route;
import io.github.fortunen.kete.Serializer;
import io.github.fortunen.kete.utils.ConfigurationUtils;
import io.github.fortunen.kete.utils.MetricsUtils;

class runTests extends TestBase {

	// =========================================================================
	// Validation Tests
	// =========================================================================

	@Test
	void shouldThrowWhenSessionIsNull() {

		// arrange

		var factory = new ProviderFactory();

		// act

		var thrown = catchThrowable(() -> factory.run(null));

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("session is required");
	}

	@Test
	void shouldThrowWhenRealmProviderIsNull() {

		// arrange

		var factory = new ProviderFactory();
		var session = mock(KeycloakSession.class);
		when(session.realms()).thenReturn(null);

		// act

		var thrown = catchThrowable(() -> factory.run(session));

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("realmProvider is required");
	}

	@Test
	void shouldThrowWhenRealmsStreamIsNull() {

		// arrange

		var factory = new ProviderFactory();
		var session = mock(KeycloakSession.class);
		var realmProvider = mock(RealmProvider.class);
		when(session.realms()).thenReturn(realmProvider);
		when(realmProvider.getRealmsStream()).thenReturn(null);

		// act

		var thrown = catchThrowable(() -> factory.run(session));

		// assert

		assertThat(thrown).isInstanceOf(NullPointerException.class);
	}

	@Test
	void shouldSetConfigurationWithEmptyEnvironment() {

		// arrange

		var factory = new ProviderFactory();
		var scope = mock(Scope.class);
		when(scope.getPropertyNames()).thenReturn(Set.of());
		factory.init(scope);

		var session = mock(KeycloakSession.class);
		var realmProvider = mock(RealmProvider.class);
		var realm = mock(RealmModel.class);
		when(session.realms()).thenReturn(realmProvider);
		when(realmProvider.getRealmsStream()).thenReturn(Stream.of(realm));
		when(realm.getName()).thenReturn("master");
		when(realm.getEventsListenersStream()).thenReturn(Stream.of());

		// act

		factory.run(session);

		// assert

		assertThat(factory.getConfiguration()).isNotNull();
	}

	// =========================================================================
	// Behavior Tests
	// =========================================================================

	@Test
	void shouldRemoveListenerFromRealmWhenConfigurationIsNull() {

		// arrange

		var env = new HashMap<String, String>();
		env.put("kete.enabled", "false"); // This makes ConfigurationUtils.createConfiguration return null

		var factory = new ProviderFactory();
		var scope = mock(Scope.class);
		when(scope.getPropertyNames()).thenReturn(Set.of());
		factory.init(scope);
		factory.setEnvironment(env);
	var session = mock(KeycloakSession.class);
	var realmProvider = mock(RealmProvider.class);
	var realm = mock(RealmModel.class);
		when(session.realms()).thenReturn(realmProvider);
		when(realmProvider.getRealmsStream()).thenReturn(Stream.of(realm));
		when(realm.getName()).thenReturn("master");
		when(realm.getEventsListenersStream()).thenReturn(Stream.of(Constants.ID));

		// act

		factory.run(session);

		// assert

		assertThat(factory.getConfiguration()).isNull();
		verify(realm).setEventsListeners(Set.of());
	}

	@Test
	void shouldDeliverEventsThroughEveryInitializedRoute() {

		// arrange

		var jsonSerializer = createSerializer("json body");
		var xmlSerializer = createSerializer("xml body");
		var firstJsonRoute = createRoute("first-json-route", jsonSerializer);
		var secondJsonRoute = createRoute("second-json-route", jsonSerializer);
		var xmlRoute = createRoute("xml-route", xmlSerializer);

		// act

		run(createConfiguration(firstJsonRoute, secondJsonRoute, xmlRoute));

		// assert

		factory.accept(createLoginEvent());

		assertThat(getSentBody(firstJsonRoute)).isEqualTo("json body");
		assertThat(getSentBody(secondJsonRoute)).isEqualTo("json body");
		assertThat(getSentBody(xmlRoute)).isEqualTo("xml body");
		verify(retryScheduler, never()).schedule(any(Runnable.class), anyLong(), any());
	}

	@Test
	void shouldConfigureRouteOnCallingThreadBeforeConnectingIt() {

		// arrange

		var route = createRoute("test-route", createSerializer("body"));
		var session = createSession();

		// act

		try (var configurationUtils = mockStatic(ConfigurationUtils.class)) {
			configurationUtils.when(() -> ConfigurationUtils.createConfiguration(any(), any())).thenReturn(createConfiguration(route));
			factory.run(session);
		}

		// assert

		var steps = inOrder(route);
		steps.verify(route).initializeConfig(session);
		steps.verify(route).initializeDestinations();
	}

	@Test
	void shouldHandleRouteInitializationFailure() {

		// arrange

		var failure = new IllegalStateException("url is required");
		var misconfiguredRoute = createRoute("misconfigured-route", createSerializer("body"));
		doThrow(failure).when(misconfiguredRoute).initializeConfig(any());
		var healthyRoute = createRoute("healthy-route", createSerializer("body"));

		// act

		run(createConfiguration(misconfiguredRoute, healthyRoute));

		// assert

		factory.accept(createLoginEvent());

		verify(healthyRoute).send(any());
		verify(misconfiguredRoute).close();
		verify(misconfiguredRoute, never()).initializeDestinations();
		verify(misconfiguredRoute, never()).send(any());
		verify(retryScheduler, never()).schedule(any(Runnable.class), anyLong(), any());
		assertThat(logRecords)
			.filteredOn(logRecord -> logRecord.getLevel() == Level.WARNING)
			.extracting(LogRecord::getMessage, LogRecord::getThrown)
			.containsExactly(tuple("Failed to initialize route : misconfigured-route", failure));
	}

	@Test
	void shouldHandleDestinationInitFailure() {

		// arrange

		var failure = new IllegalStateException("connection refused");
		var unreachableRoute = createRoute("unreachable-route", createSerializer("body"));
		doThrow(failure).doNothing().when(unreachableRoute).initializeDestinations();
		var healthyRoute = createRoute("healthy-route", createSerializer("body"));

		// act

		run(createConfiguration(unreachableRoute, healthyRoute));

		// assert

		factory.accept(createLoginEvent());

		verify(healthyRoute).send(any());
		verify(unreachableRoute).resetDestinations();
		verify(unreachableRoute, never()).close();
		verify(unreachableRoute, never()).send(any());
		assertThat(logRecords)
			.filteredOn(logRecord -> logRecord.getLevel() == Level.WARNING)
			.extracting(LogRecord::getMessage, LogRecord::getThrown)
			.containsExactly(tuple("Failed to initialize route : unreachable-route (will retry in the background)", failure));
	}

	@Test
	void shouldConnectUnreachableRouteInBackground() {

		// arrange

		var route = createRoute("late-route", createSerializer("body"));
		doThrow(new IllegalStateException("connection refused")).doNothing().when(route).initializeDestinations();
		run(createConfiguration(route));

		// act

		getScheduledRetry(30_000).run();

		// assert

		factory.accept(createLoginEvent());

		verify(route).send(any());
		verify(retryScheduler, times(1)).schedule(any(Runnable.class), anyLong(), any());
	}

	@Test
	void shouldWaitLongerBetweenRetriesUpToFiveMinutes() {

		// arrange

		var route = createRoute("down-route", createSerializer("body"));
		doThrow(new IllegalStateException("connection refused")).when(route).initializeDestinations();

		// act

		run(createConfiguration(route));
		getScheduledRetry(30_000).run();
		getScheduledRetry(60_000).run();
		getScheduledRetry(120_000).run();
		getScheduledRetry(240_000).run();
		getScheduledRetry(300_000).run();

		// assert

		var delays = ArgumentCaptor.forClass(Long.class);
		verify(retryScheduler, times(6)).schedule(any(Runnable.class), delays.capture(), eq(TimeUnit.MILLISECONDS));
		assertThat(delays.getAllValues()).containsExactly(30_000L, 60_000L, 120_000L, 240_000L, 300_000L, 300_000L);
	}

	@Test
	void shouldNotScheduleRetriesOnceShutDown() {

		// arrange

		var route = createRoute("down-route", createSerializer("body"));
		doThrow(new IllegalStateException("connection refused")).when(route).initializeDestinations();
		when(retryScheduler.isShutdown()).thenReturn(true);

		// act

		run(createConfiguration(route));

		// assert

		verify(retryScheduler, never()).schedule(any(Runnable.class), anyLong(), any());
	}

	@Test
	void shouldPublishMetricsOfRoutes() {

		// arrange

		var firstRoute = createRoute("first-route", createSerializer("body"));
		var secondRoute = createRoute("second-route", createSerializer("body"));
		when(firstRoute.getDestinationPool().getNumIdle()).thenReturn(3);
		when(firstRoute.getInFlight()).thenReturn(new AtomicInteger(7));
		var misconfiguredRoute = createRoute("misconfigured-route", createSerializer("body"));
		doThrow(new IllegalStateException("url is required")).when(misconfiguredRoute).initializeConfig(any());
		var unreachableRoute = createRoute("unreachable-route", createSerializer("body"));
		doThrow(new IllegalStateException("connection refused")).when(unreachableRoute).initializeDestinations();

		// act

		run(createConfiguration(firstRoute, secondRoute, misconfiguredRoute, unreachableRoute));

		// assert

		assertThat(getGauge(".routes.active")).isEqualTo(2);
		assertThat(getGauge(".routes.failed")).isEqualTo(2);
		assertThat(getGauge(".pool.idle", "route", "first-route")).isEqualTo(3);
		assertThat(getGauge(".events.inflight", "route", "first-route")).isEqualTo(7);
	}

	@Test
	void shouldNotPublishMetricsUnlessEnabled() {

		// arrange

		var configuration = createConfiguration(createRoute("test-route", createSerializer("body")));
		configuration.setMetricsEnabled(false);
		MetricsUtils.configure(true);

		// act

		run(configuration);

		// assert

		assertThat(meterRegistry.getMeters()).isEmpty();
	}

	@Test
	void shouldAddListenerToRealmWithMatchingRoute() {

		// arrange

		var route = createRoute("test-route", createSerializer("body"));
		var realm = createRealm("master", "jboss-logging");

		// act

		run(createConfiguration(route), realm);

		// assert

		verify(realm).setEventsEnabled(true);
		verify(realm).setAdminEventsEnabled(true);
		verify(realm).setAdminEventsDetailsEnabled(true);
		verify(realm).setEnabledEventTypes(Arrays.stream(EventType.values()).map(EventType::name).collect(Collectors.toSet()));
		verify(realm).setEventsListeners(Set.of("jboss-logging", Constants.ID));
	}

	@Test
	void shouldRemoveListenerFromRealmWithNoMatchingRoute() {

		// arrange

		var route = createRoute("test-route", createSerializer("body"));
		var formerRealm = createRealm("former-realm", "jboss-logging", Constants.ID);
		var otherRealm = createRealm("other-realm", "jboss-logging");

		// act

		run(createConfiguration(route), formerRealm, otherRealm);

		// assert

		verify(formerRealm).setEventsListeners(Set.of("jboss-logging"));
		verify(formerRealm, never()).setEventsEnabled(anyBoolean());
		verify(otherRealm, never()).setEventsListeners(any());
		verify(otherRealm, never()).setEventsEnabled(anyBoolean());
	}

	@Test
	void shouldHandleNullRoutesInConfiguration() {

		// arrange

		var realm = createRealm("master", "jboss-logging", Constants.ID);

		// act

		run(createConfiguration((Route[]) null), realm);

		// assert

		assertThat(factory.getSerializersWithRoutes()).isEmpty();
		assertThat(getGauge(".routes.active")).isZero();
		verify(realm).setEventsListeners(Set.of("jboss-logging"));
	}

	private Runnable getScheduledRetry(long delayMillis) {

		var retry = ArgumentCaptor.forClass(Runnable.class);
		verify(retryScheduler).schedule(retry.capture(), eq(delayMillis), eq(TimeUnit.MILLISECONDS));

		return retry.getValue();
	}

	private static String getSentBody(Route route) {

		var message = ArgumentCaptor.forClass(EventMessage.class);
		verify(route).send(message.capture());

		return new String(message.getValue().eventBody());
	}

	private static Serializer createSerializer(String body) {

		var serializer = mock(Serializer.class);
		when(serializer.serialize(any(Event.class))).thenReturn(body.getBytes());

		return serializer;
	}

	private static Event createLoginEvent() {

		var event = new Event();
		event.setId("event-123");
		event.setType(EventType.LOGIN);
		event.setRealmName("master");

		return event;
	}
}
