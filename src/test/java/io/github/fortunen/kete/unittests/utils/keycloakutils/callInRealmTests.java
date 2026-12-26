package io.github.fortunen.kete.unittests.utils.keycloakutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiFunction;

import org.junit.jupiter.api.Test;
import org.keycloak.models.KeycloakContext;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.models.KeycloakSessionTaskWithResult;
import org.keycloak.models.RealmModel;
import org.keycloak.models.RealmProvider;
import org.keycloak.models.utils.KeycloakModelUtils;

import io.github.fortunen.kete.utils.KeycloakUtils;

public class callInRealmTests {

	@Test
	public void shouldBindTheSessionToTheRealmBeforeTheTaskRuns() {

		// arrange

		var session = createSession();
		var realm = mock(RealmModel.class);
		var boundBeforeTask = new AtomicBoolean();
		when(session.realms().getRealmByName("events")).thenReturn(realm);

		// act

		var result = call(session, "events", (taskSession, taskRealm) -> {
			verify(taskSession.getContext()).setRealm(taskRealm);
			boundBeforeTask.set(taskSession == session && taskRealm == realm);
			return "done";
		});

		// assert

		assertThat(result).hasValue("done");
		assertThat(boundBeforeTask).isTrue();
	}

	@Test
	public void shouldReturnEmptyWithoutRunningTheTaskWhenTheRealmDoesNotExist() {

		// arrange

		var session = createSession();
		var taskRan = new AtomicBoolean();

		// act

		var result = call(session, "missing", (taskSession, taskRealm) -> {
			taskRan.set(true);
			return "done";
		});

		// assert

		assertThat(result).isEmpty();
		assertThat(taskRan).isFalse();
		verify(session.getContext(), never()).setRealm(any());
	}

	@Test
	public void shouldPassOnTheFailureOfTheTask() {

		// arrange

		var session = createSession();
		var realm = mock(RealmModel.class);
		var failure = new IllegalArgumentException("Session not bound to a realm");
		when(session.realms().getRealmByName("events")).thenReturn(realm);

		// act

		var thrown = catchThrowable(() -> call(session, "events", (taskSession, taskRealm) -> {
			throw failure;
		}));

		// assert

		assertThat(thrown).isSameAs(failure);
	}

	@Test
	public void shouldThrowWhenSessionFactoryIsNull() {

		// act

		var thrown = catchThrowable(() -> KeycloakUtils.callInRealm(null, "events", (session, realm) -> "done"));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("sessionFactory is required");
	}

	@Test
	public void shouldThrowWhenRealmNameIsBlank() {

		// arrange

		var sessionFactory = mock(KeycloakSessionFactory.class);

		// act

		var thrown = catchThrowable(() -> KeycloakUtils.callInRealm(sessionFactory, "   ", (session, realm) -> "done"));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("realmName is required");
	}

	@Test
	public void shouldThrowWhenTaskIsNull() {

		// arrange

		var sessionFactory = mock(KeycloakSessionFactory.class);

		// act

		var thrown = catchThrowable(() -> KeycloakUtils.callInRealm(sessionFactory, "events", null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("task is required");
	}

	private static KeycloakSession createSession() {

		var session = mock(KeycloakSession.class);
		var context = mock(KeycloakContext.class);
		var realmProvider = mock(RealmProvider.class);
		when(session.getContext()).thenReturn(context);
		when(session.realms()).thenReturn(realmProvider);

		return session;
	}

	// Keycloak's own job runner needs classes that only a running server has (since 26.7)

	private static <T> Optional<T> call(KeycloakSession session, String realmName, BiFunction<KeycloakSession, RealmModel, T> task) {

		var sessionFactory = mock(KeycloakSessionFactory.class);

		try (var keycloakModelUtils = mockStatic(KeycloakModelUtils.class)) {

			keycloakModelUtils.when(() -> KeycloakModelUtils.runJobInTransactionWithResult(eq(sessionFactory), any(KeycloakSessionTaskWithResult.class)))
				.thenAnswer(invocation -> invocation.<KeycloakSessionTaskWithResult<?>>getArgument(1).run(session));

			return KeycloakUtils.callInRealm(sessionFactory, realmName, task);
		}
	}
}
