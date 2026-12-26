package io.github.fortunen.kete.unittests.providerfactory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.net.URI;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.LogRecord;

import org.apache.commons.pool2.impl.GenericObjectPool;
import org.junit.jupiter.api.Test;
import org.keycloak.events.Event;
import org.keycloak.events.EventType;
import org.mockito.ArgumentCaptor;

import com.nimbusds.oauth2.sdk.TokenRequest;
import com.nimbusds.oauth2.sdk.token.AccessToken;
import com.nimbusds.oauth2.sdk.token.BearerAccessToken;

import io.github.fortunen.kete.Destination;
import io.github.fortunen.kete.DestinationConfig;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.OAuthMaterial;
import io.github.fortunen.kete.OAuthMaterial.OAuthMode;
import io.github.fortunen.kete.ProviderFactory;
import io.github.fortunen.kete.Route;
import io.github.fortunen.kete.Serializer;
import io.github.fortunen.kete.SerializerRoutes;
import io.github.fortunen.kete.utils.JwtUtils;
import io.github.fortunen.kete.utils.LogThrottle;
import io.github.fortunen.kete.utils.MetricsUtils;
import lombok.SneakyThrows;

class acceptEventTests extends TestBase {

	@Test
	void shouldGracefullyIgnoreNullEvent() {

		// arrange

		var factory = new ProviderFactory();

		// act & assert

		assertThatCode(() -> factory.accept((Event) null)).doesNotThrowAnyException();
	}

	@Test
	void shouldGracefullyHandleUninitializedState() {

		// arrange

		var factory = new ProviderFactory();
		var event = mock(Event.class);

		// act & assert

		assertThatCode(() -> factory.accept(event)).doesNotThrowAnyException();
	}

	@Test
	void shouldGracefullyHandleEmptyRoutes() {

		// arrange

		var factory = new ProviderFactory();
		factory.setSerializersWithRoutes(new SerializerRoutes[0]);
		var event = mock(Event.class);

		// act & assert

		assertThatCode(() -> factory.accept(event)).doesNotThrowAnyException();
	}

	@Test
	void shouldTellSuccessFromError() {

		// arrange

		var route = createRoute("test-route", createSerializer());
		factory.setSerializersWithRoutes(new SerializerRoutes[] { new SerializerRoutes(route.getSerializer(), List.of(route)) });
		var login = createEvent("event-1", EventType.LOGIN);
		var failedLogin = createEvent("event-2", EventType.LOGIN_ERROR);
		failedLogin.setError("invalid_user_credentials");

		// act

		factory.accept(login);
		factory.accept(failedLogin);

		// assert

		var messages = ArgumentCaptor.forClass(EventMessage.class);
		verify(route, times(2)).send(messages.capture());
		assertThat(messages.getAllValues())
			.extracting(EventMessage::eventId, EventMessage::result)
			.containsExactly(tuple("event-1", "SUCCESS"), tuple("event-2", "ERROR"));
	}

	@Test
	void shouldDeliverToOtherRoutesWhenOneFails() {

		// arrange

		MetricsUtils.configure(true);
		var failure = new IllegalStateException("broker is gone");
		var failingRoute = createRoute("failing-route", createSerializer());
		doThrow(failure).when(failingRoute).send(any());
		var healthyRoute = createRoute("healthy-route", failingRoute.getSerializer());
		factory.setSerializersWithRoutes(new SerializerRoutes[] { new SerializerRoutes(failingRoute.getSerializer(), List.of(failingRoute, healthyRoute)) });

		// act

		factory.accept(createEvent("event-1", EventType.LOGIN));
		factory.accept(createEvent("event-2", EventType.LOGIN));

		// assert

		verify(healthyRoute, times(2)).send(any());
		assertThat(getCount(".events.forwarded.total", "route", "healthy-route", "event_type", "LOGIN", "realm", "master")).isEqualTo(2);
		assertThat(getCount(".events.failed.total", "route", "failing-route", "event_type", "LOGIN", "realm", "master", "error_type", "IllegalStateException")).isEqualTo(2);
		assertThat(meterRegistry.find("kete.events.forwarded.total").tag("route", "failing-route").counter()).isNull();
		assertThat(logRecords)
			.as("one stack trace per route per minute")
			.extracting(LogRecord::getMessage, LogRecord::getThrown)
			.containsExactly(tuple("Failed to send LOGIN : event-1 : to route : failing-route", failure));
	}

	@Test
	void shouldCountAndLogEventsThatCannotBeSerialized() {

		// arrange

		MetricsUtils.configure(true);
		var failure = new IllegalArgumentException("cannot write event");
		var serializer = mock(Serializer.class);
		when(serializer.serialize(any(Event.class))).thenThrow(failure);
		var serializerName = serializer.getClass().getSimpleName();
		var route = createRoute("test-route", serializer);
		factory.setSerializersWithRoutes(new SerializerRoutes[] { new SerializerRoutes(serializer, List.of(route)) });

		// act

		factory.accept(createEvent("event-1", EventType.LOGIN));
		factory.accept(createEvent("event-2", EventType.LOGIN));

		// assert

		assertThat(getCount(".events.serialization.failed.total", "serializer", serializerName, "event_type", "LOGIN", "realm", "master", "error_type", "IllegalArgumentException")).isEqualTo(2);
		assertThat(logRecords)
			.as("one stack trace per serializer per minute")
			.extracting(LogRecord::getMessage, LogRecord::getThrown)
			.containsExactly(tuple("Failed to serialize LOGIN : event-1 : with " + serializerName, failure));
	}

	@Test
	void shouldSayHowManyFailuresWereNotLogged() {

		// arrange

		try (var logThrottles = mockConstruction(LogThrottle.class, (logThrottle, context) -> when(logThrottle.permit(anyString())).thenReturn(12L))) {
			factory = createFactory();
		}

		var route = createRoute("failing-route", createSerializer());
		doThrow(new IllegalStateException("broker is gone")).when(route).send(any());
		factory.setSerializersWithRoutes(new SerializerRoutes[] { new SerializerRoutes(route.getSerializer(), List.of(route)) });

		// act

		factory.accept(createEvent("event-1", EventType.LOGIN));

		// assert

		assertThat(getLoggedMessages()).containsExactly("Failed to send LOGIN : event-1 : to route : failing-route (12 similar failures suppressed in the last minute)");
	}

	@Test
	void shouldNotLoopWhenKeycloakRefusesTheClientsOfTwoRoutes() {

		// arrange

		var serializer = createSerializer();
		var auditRoute = createRoute("audit-route", serializer);
		var ordersRoute = createOAuthRoute("orders-route", serializer, "orders-client");
		var billingRoute = createOAuthRoute("billing-route", serializer, "billing-client");
		factory.setSerializersWithRoutes(new SerializerRoutes[] { new SerializerRoutes(serializer, List.of(ordersRoute, billingRoute, auditRoute)) });

		// act

		var refusedClients = deliverWithKeycloak(createEvent("event-1", EventType.LOGIN_ERROR), clientId -> {
			throw new IOException("OAuth token request failed: invalid_client");
		});

		// assert

		assertThat(refusedClients).containsExactly("orders-client", "billing-client");
		verify(auditRoute, times(3)).send(any());
	}

	@Test
	void shouldNotLoopWhenEveryTokenLivesOnlySeconds() {

		// arrange

		var serializer = createSerializer();
		var route = createOAuthRoute("orders-route", serializer, "orders-client");
		factory.setSerializersWithRoutes(new SerializerRoutes[] { new SerializerRoutes(serializer, List.of(route)) });

		// act

		var clientsThatLoggedIn = deliverWithKeycloak(createEvent("event-1", EventType.LOGIN), clientId -> new BearerAccessToken("token", 20, null));

		// assert

		assertThat(clientsThatLoggedIn).containsExactly("orders-client");
	}

	@Test
	void shouldForwardRefusedLoginsOfItsOwnClientWhileTheRouteGetsTokens() throws Exception {

		// arrange

		var serializer = createSerializer();
		var route = createOAuthRoute("orders-route", serializer, "orders-client");
		var destination = route.getDestinationPool().borrowObject();
		factory.setSerializersWithRoutes(new SerializerRoutes[] { new SerializerRoutes(serializer, List.of(route)) });
		var guessedSecret = createRefusedLogin("event-1", "orders-client");

		// act

		deliverWithKeycloak(guessedSecret, clientId -> new BearerAccessToken("token", 300, null));

		// assert

		var messages = ArgumentCaptor.forClass(EventMessage.class);
		verify(destination, times(2)).send(messages.capture());
		assertThat(messages.getAllValues()).extracting(EventMessage::eventType).containsExactly("CLIENT_LOGIN_ERROR", "CLIENT_LOGIN");
	}

	@Test
	void shouldKeepTryingWithEveryOtherEventUntilTheRouteGetsATokenAgain() throws Exception {

		// arrange

		var serializer = createSerializer();
		var route = createOAuthRoute("orders-route", serializer, "orders-client");
		var destination = route.getDestinationPool().borrowObject();
		var refusals = new AtomicInteger(3);
		factory.setSerializersWithRoutes(new SerializerRoutes[] { new SerializerRoutes(serializer, List.of(route)) });
		TokenEndpoint tokenEndpoint = clientId -> {

			if (refusals.getAndDecrement() > 0) {
				throw new IOException("OAuth token request failed: invalid_client");
			}

			return new BearerAccessToken("token", 300, null);
		};

		// act

		deliverWithKeycloak(createEvent("event-1", EventType.LOGIN), tokenEndpoint);
		deliverWithKeycloak(createRefusedLogin("event-2", "shop"), tokenEndpoint);
		deliverWithKeycloak(createRefusedLogin("event-3", null), tokenEndpoint);
		deliverWithKeycloak(createRefusedLogin("event-4", "shop"), tokenEndpoint);
		deliverWithKeycloak(createRefusedLogin("event-5", "orders-client"), tokenEndpoint);

		// assert

		assertThat(refusals).as("every event led to one token request until one succeeded").hasValue(-1);
		var messages = ArgumentCaptor.forClass(EventMessage.class);
		verify(destination, times(6)).send(messages.capture());
		assertThat(messages.getAllValues()).extracting(EventMessage::eventId).containsExactly("event-1", "event-2", "event-3", "event-4", "login-of-orders-client", "event-5");
	}

	// answers token requests like Keycloak, which reports each of them as an event of its own, and returns the clients that asked

	private List<String> deliverWithKeycloak(Event event, TokenEndpoint tokenEndpoint) {

		var clients = new ArrayList<String>();
		var events = new ArrayDeque<Event>(List.of(event));

		try (var jwtUtils = mockStatic(JwtUtils.class)) {

			jwtUtils.when(() -> JwtUtils.exchange(any(), anyInt())).thenAnswer(invocation -> {

				var clientId = invocation.<TokenRequest>getArgument(0).getClientAuthentication().getClientID().getValue();

				clients.add(clientId);

				try {

					var token = tokenEndpoint.request(clientId);
					var login = createEvent("login-of-" + clientId, EventType.CLIENT_LOGIN);
					login.setClientId(clientId);
					events.add(login);

					return token;

				} catch (IOException exception) {
					events.add(createRefusedLogin("refused-login-of-" + clientId, clientId));
					throw exception;
				}
			});

			while (!events.isEmpty() && clients.size() < 100) {
				factory.accept(events.poll());
			}
		}

		return clients;
	}

	@SuppressWarnings("unchecked")
	@SneakyThrows
	private static Route createOAuthRoute(String name, Serializer serializer, String clientId) {

		var oauth = OAuthMaterial.builder()
			.withEnabled(true)
			.withMode(OAuthMode.EXTERNAL)
			.withTokenUri(URI.create("http://localhost/token"))
			.withClientId(clientId)
			.withClientSecret("test-secret")
			.build();

		var destinationConfig = mock(DestinationConfig.class);
		when(destinationConfig.getOauth()).thenReturn(oauth);

		var destination = mock(Destination.class);
		doAnswer(invocation -> oauth.getAccessToken()).when(destination).send(any());

		var destinationPool = mock(GenericObjectPool.class);
		when(destinationPool.borrowObject()).thenReturn(destination);

		var route = new Route();
		route.setName(name);
		route.setSerializer(serializer);
		route.setDestinationPool(destinationPool);
		route.setDestinationConfig(destinationConfig);

		return route;
	}

	private static Event createRefusedLogin(String id, String clientId) {

		var event = createEvent(id, EventType.CLIENT_LOGIN_ERROR);
		event.setClientId(clientId);
		event.setError("invalid_client_credentials");

		return event;
	}

	@FunctionalInterface
	private interface TokenEndpoint {
		AccessToken request(String clientId) throws IOException;
	}

	private static Serializer createSerializer() {

		var serializer = mock(Serializer.class);
		when(serializer.serialize(any(Event.class))).thenReturn("body".getBytes());

		return serializer;
	}

	private static Event createEvent(String id, EventType type) {

		var event = new Event();
		event.setId(id);
		event.setType(type);
		event.setRealmName("master");

		return event;
	}

	@Test
	void shouldSkipAndLogEventWithoutType() {

		// arrange

		var route = createRoute("test-route", createSerializer());
		factory.setSerializersWithRoutes(new SerializerRoutes[] { new SerializerRoutes(route.getSerializer(), List.of(route)) });

		// act

		factory.accept(createEvent("event-1", null));

		// assert

		verify(route, never()).send(any());
		assertThat(getLoggedMessages()).contains("Event has null type, skipping: event-1");
	}

	@Test
	void shouldSendOnlyToRoutesThatAcceptTheRealmAndTheEvent() {

		// arrange

		var serializer = createSerializer();
		var acceptingRoute = createRoute("accepting-route", serializer);
		var otherRealmRoute = createRoute("other-realm-route", serializer);
		when(otherRealmRoute.acceptRealm("master")).thenReturn(false);
		var otherEventRoute = createRoute("other-event-route", serializer);
		when(otherEventRoute.acceptEvent("LOGIN")).thenReturn(false);
		factory.setSerializersWithRoutes(new SerializerRoutes[] { new SerializerRoutes(serializer, List.of(otherRealmRoute, otherEventRoute, acceptingRoute)) });

		// act

		factory.accept(createEvent("event-1", EventType.LOGIN));

		// assert

		verify(acceptingRoute).send(any());
		verify(otherRealmRoute, never()).send(any());
		verify(otherEventRoute, never()).send(any());
	}
}
