package io.github.fortunen.kete.unittests.providerfactory;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.stream.Stream;

import org.apache.commons.pool2.impl.GenericObjectPool;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.models.KeycloakSessionTask;
import org.keycloak.models.RealmModel;
import org.keycloak.models.RealmProvider;
import org.keycloak.models.utils.KeycloakModelUtils;

import com.google.common.util.concurrent.MoreExecutors;

import io.github.fortunen.kete.Configuration;
import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.Destination;
import io.github.fortunen.kete.Matcher;
import io.github.fortunen.kete.ProviderFactory;
import io.github.fortunen.kete.Route;
import io.github.fortunen.kete.Serializer;
import io.github.fortunen.kete.utils.ConfigurationUtils;
import io.github.fortunen.kete.utils.ExecutorUtils;
import io.github.fortunen.kete.utils.MetricsUtils;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import io.micrometer.core.instrument.Metrics;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

public class TestBase {

	protected ProviderFactory factory;
	protected SimpleMeterRegistry meterRegistry;
	protected ScheduledExecutorService retryScheduler;
	protected final List<LogRecord> logRecords = new CopyOnWriteArrayList<>();

	private final Logger logger = Logger.getLogger(ProviderFactory.class.getName());
	private final Handler logHandler = new Handler() {

		@Override
		public void publish(LogRecord logRecord) {
			logRecords.add(logRecord);
		}

		@Override
		public void flush() {}

		@Override
		public void close() {}
	};

	@BeforeEach
	void setUp() {

		Metrics.globalRegistry.forEachMeter(Metrics.globalRegistry::remove);
		meterRegistry = new SimpleMeterRegistry();
		Metrics.globalRegistry.add(meterRegistry);
		logger.addHandler(logHandler);
		retryScheduler = mock(ScheduledExecutorService.class);
		factory = createFactory();
	}

	@AfterEach
	void tearDown() {

		logger.removeHandler(logHandler);
		Metrics.globalRegistry.remove(meterRegistry);
		meterRegistry.close();
		MetricsUtils.configure(false);
	}

	// events are delivered on the calling thread and nothing is retried unless the test runs the scheduled task

	protected ProviderFactory createFactory() {

		try (var executorUtils = mockStatic(ExecutorUtils.class)) {

			executorUtils.when(() -> ExecutorUtils.createScheduler(anyString())).thenReturn(retryScheduler);

			var providerFactory = new ProviderFactory();
			providerFactory.setEventExecutor(MoreExecutors.newDirectExecutorService());

			return providerFactory;
		}
	}

	protected void run(Configuration configuration, RealmModel... realms) {

		var session = createSession(realms);

		try (var configurationUtils = mockStatic(ConfigurationUtils.class)) {
			configurationUtils.when(() -> ConfigurationUtils.createConfiguration(any(), any())).thenReturn(configuration);
			factory.run(session);
		}
	}

	// Keycloak's own job runner needs classes that only a running server has (since 26.7)

	protected void runInKeycloak(KeycloakSessionFactory sessionFactory, KeycloakSession session, Runnable action) {

		try (var keycloakModelUtils = mockStatic(KeycloakModelUtils.class)) {

			keycloakModelUtils.when(() -> KeycloakModelUtils.runJobInTransaction(eq(sessionFactory), any(KeycloakSessionTask.class))).thenAnswer(invocation -> {
				invocation.<KeycloakSessionTask>getArgument(1).run(session);
				return null;
			});

			action.run();
		}
	}

	protected Configuration createConfiguration(Route... routes) {

		var configuration = new Configuration();
		configuration.setSupportTheProject(false);
		configuration.setMetricsEnabled(true);
		configuration.setRoutes(routes);

		return configuration;
	}

	protected KeycloakSession createSession(RealmModel... realms) {

		var session = mock(KeycloakSession.class);
		var realmProvider = mock(RealmProvider.class);
		when(session.realms()).thenReturn(realmProvider);
		when(realmProvider.getRealmsStream()).thenAnswer(invocation -> Stream.of(realms));

		return session;
	}

	protected RealmModel createRealm(String name, String... eventsListeners) {

		var realm = mock(RealmModel.class);
		when(realm.getName()).thenReturn(name);
		when(realm.getEventsListenersStream()).thenAnswer(invocation -> Stream.of(eventsListeners));

		return realm;
	}

	@SuppressWarnings("unchecked")
	protected Route createRoute(String name, Serializer serializer) {

		var route = mock(Route.class);
		when(route.getName()).thenReturn(name);
		when(route.getSerializer()).thenReturn(serializer);
		when(route.getRealmMatchers()).thenReturn(new Matcher[0]);
		when(route.getEventMatchers()).thenReturn(new Matcher[0]);
		when(route.getInFlight()).thenReturn(new AtomicInteger());
		when(route.getDestinationPool()).thenReturn(mock(GenericObjectPool.class));
		when(route.acceptRealm("master")).thenReturn(true);
		when(route.acceptEvent(anyString())).thenReturn(true);

		return route;
	}

	// a real route with one destination; maxAttempts 0 means a route without retry

	@SuppressWarnings("unchecked")
	protected Route createRouteWithRetry(String name, int maxAttempts, Destination<?> destination) throws Exception {

		var pool = mock(GenericObjectPool.class);
		when(pool.borrowObject()).thenReturn(destination);

		var route = new Route();
		route.setName(name);
		route.setDestinationPool(pool);
		route.setSerializer(mock(Serializer.class));

		if (maxAttempts > 0) {
			route.setRetry(Retry.of(name, RetryConfig.custom().maxAttempts(maxAttempts).waitDuration(Duration.ofMillis(1)).build()));
		}

		return route;
	}

	protected double getGauge(String name, String... tags) {
		return meterRegistry.get(Constants.ID + name).tags(tags).gauge().value();
	}

	protected double getCount(String name, String... tags) {
		return meterRegistry.get(Constants.ID + name).tags(tags).counter().count();
	}

	protected List<String> getLoggedMessages() {
		return logRecords.stream().map(LogRecord::getMessage).toList();
	}
}
