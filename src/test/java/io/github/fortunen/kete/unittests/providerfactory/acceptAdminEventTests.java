package io.github.fortunen.kete.unittests.providerfactory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.keycloak.events.admin.AdminEvent;
import org.keycloak.events.admin.OperationType;
import org.keycloak.events.admin.ResourceType;
import org.mockito.ArgumentCaptor;

import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.ProviderFactory;
import io.github.fortunen.kete.Serializer;
import io.github.fortunen.kete.SerializerRoutes;

class acceptAdminEventTests extends TestBase {

	@Test
	void shouldGracefullyIgnoreNullAdminEvent() {

		// arrange

		var factory = new ProviderFactory();

		// act & assert

		assertThatCode(() -> factory.accept(null, false)).doesNotThrowAnyException();
	}

	@Test
	void shouldGracefullyHandleUninitializedState() {

		// arrange

		var factory = new ProviderFactory();
		var event = mock(AdminEvent.class);

		// act & assert

		assertThatCode(() -> factory.accept(event, false)).doesNotThrowAnyException();
	}

	@Test
	void shouldGracefullyHandleEmptyRoutes() {

		// arrange

		var factory = new ProviderFactory();
		factory.setSerializersWithRoutes(new SerializerRoutes[0]);
		var event = mock(AdminEvent.class);

		// act & assert

		assertThatCode(() -> factory.accept(event, false)).doesNotThrowAnyException();
	}

	@Test
	void shouldTellSuccessFromError() {

		// arrange

		var created = createAdminEvent("event-1");
		var failed = createAdminEvent("event-2");
		failed.setError("user_exists");

		var serializer = mock(Serializer.class);
		when(serializer.serialize(created)).thenReturn("created".getBytes());
		when(serializer.serialize(failed)).thenReturn("failed".getBytes());
		var route = createRoute("test-route", serializer);
		factory.setSerializersWithRoutes(new SerializerRoutes[] { new SerializerRoutes(serializer, List.of(route)) });

		// act

		factory.accept(created, true);
		factory.accept(failed, true);

		// assert

		var messages = ArgumentCaptor.forClass(EventMessage.class);
		verify(route, times(2)).send(messages.capture());
		assertThat(messages.getAllValues())
			.extracting(EventMessage::eventId, EventMessage::result, message -> new String(message.eventBody()))
			.containsExactly(tuple("event-1", "SUCCESS", "created"), tuple("event-2", "ERROR", "failed"));
	}

	private static AdminEvent createAdminEvent(String id) {

		var event = new AdminEvent();
		event.setId(id);
		event.setRealmName("master");
		event.setResourceType(ResourceType.USER);
		event.setOperationType(OperationType.CREATE);

		return event;
	}

	@Test
	void shouldSkipAndLogEventsWithoutResourceOrOperationType() {

		// arrange

		var route = createRoute("test-route", mock(Serializer.class));
		factory.setSerializersWithRoutes(new SerializerRoutes[] { new SerializerRoutes(route.getSerializer(), List.of(route)) });
		var withoutResourceType = createAdminEvent("event-1");
		withoutResourceType.setResourceType(null);
		var withoutOperationType = createAdminEvent("event-2");
		withoutOperationType.setOperationType(null);

		// act

		factory.accept(withoutResourceType, true);
		factory.accept(withoutOperationType, true);

		// assert

		verify(route, never()).send(any());
		assertThat(getLoggedMessages()).contains(
			"AdminEvent has null resourceType or operationType, skipping: event-1",
			"AdminEvent has null resourceType or operationType, skipping: event-2");
	}
}
