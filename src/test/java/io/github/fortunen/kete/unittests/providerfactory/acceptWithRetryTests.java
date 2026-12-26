package io.github.fortunen.kete.unittests.providerfactory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.util.List;
import java.util.logging.LogRecord;

import org.junit.jupiter.api.Test;
import org.keycloak.events.Event;
import org.keycloak.events.EventType;

import io.github.fortunen.kete.Destination;
import io.github.fortunen.kete.SerializerRoutes;
import io.github.fortunen.kete.utils.MetricsUtils;

class acceptWithRetryTests extends TestBase {

	@Test
	void shouldDeliverAnEventThatSucceedsAtTheSecondAttempt() throws Exception {

		// arrange

		MetricsUtils.configure(true);
		var failure = new IllegalStateException("broker is gone");
		var destination = mock(Destination.class);
		doThrow(failure).doNothing().when(destination).send(any());
		var route = createRouteWithRetry("test-route", 3, destination);
		factory.setSerializersWithRoutes(new SerializerRoutes[] { new SerializerRoutes(route.getSerializer(), List.of(route)) });

		// act

		factory.accept(createLoginEvent());

		// assert

		verify(destination, times(2)).send(any());
		assertThat(getCount(".events.forwarded.total", "route", "test-route", "event_type", "LOGIN", "realm", "master")).isEqualTo(1);
		assertThat(meterRegistry.find("kete.events.failed.total").counter()).isNull();
		assertThat(logRecords).isEmpty();
	}

	@Test
	void shouldReportAnEventOnceWhenEveryAttemptFails() throws Exception {

		// arrange

		MetricsUtils.configure(true);
		var failure = new IllegalStateException("broker is gone");
		var destination = mock(Destination.class);
		doThrow(failure).when(destination).send(any());
		var route = createRouteWithRetry("test-route", 3, destination);
		factory.setSerializersWithRoutes(new SerializerRoutes[] { new SerializerRoutes(route.getSerializer(), List.of(route)) });

		// act

		factory.accept(createLoginEvent());

		// assert

		verify(destination, times(3)).send(any());
		assertThat(getCount(".events.failed.total", "route", "test-route", "event_type", "LOGIN", "realm", "master", "error_type", "IllegalStateException")).isEqualTo(1);
		assertThat(meterRegistry.find("kete.events.forwarded.total").counter()).isNull();
		assertThat(logRecords)
			.extracting(LogRecord::getMessage, LogRecord::getThrown)
			.containsExactly(tuple("Failed to send LOGIN : event-1 : to route : test-route", failure));
	}

	@Test
	void shouldNotRepeatAnEventWhenTheRouteHasNoRetry() throws Exception {

		// arrange

		MetricsUtils.configure(true);
		var failure = new IllegalStateException("broker is gone");
		var destination = mock(Destination.class);
		doThrow(failure).when(destination).send(any());
		var route = createRouteWithRetry("test-route", 0, destination);
		factory.setSerializersWithRoutes(new SerializerRoutes[] { new SerializerRoutes(route.getSerializer(), List.of(route)) });

		// act

		factory.accept(createLoginEvent());

		// assert

		verify(destination, times(1)).send(any());
		assertThat(getCount(".events.failed.total", "route", "test-route", "event_type", "LOGIN", "realm", "master", "error_type", "IllegalStateException")).isEqualTo(1);
		assertThat(meterRegistry.find("kete.events.forwarded.total").counter()).isNull();
		assertThat(logRecords)
			.extracting(LogRecord::getMessage, LogRecord::getThrown)
			.containsExactly(tuple("Failed to send LOGIN : event-1 : to route : test-route", failure));
	}

	private static Event createLoginEvent() {

		var event = new Event();
		event.setId("event-1");
		event.setRealmName("master");
		event.setType(EventType.LOGIN);

		return event;
	}
}
