package io.github.fortunen.kete.unittests.providerfactory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.logging.LogRecord;

import org.junit.jupiter.api.Test;
import org.keycloak.events.Event;
import org.keycloak.events.EventType;
import org.mockito.ArgumentCaptor;

import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.ProviderFactory;
import io.github.fortunen.kete.Serializer;
import io.github.fortunen.kete.SerializerRoutes;
import io.github.fortunen.kete.utils.LogThrottle;
import io.github.fortunen.kete.utils.MetricsUtils;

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
}
