package io.github.fortunen.kete.unittests.utils.keycloakutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.keycloak.credential.CredentialModel;
import org.keycloak.models.ClientModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.SubjectCredentialManager;
import org.keycloak.models.UserModel;
import org.keycloak.models.UserProvider;
import org.keycloak.services.managers.ClientManager;

import io.github.fortunen.kete.utils.KeycloakUtils;

public class ensureServiceAccountClientTests {

	@Test
	public void shouldCreateClientThatCanOnlyRequestTokensForItself() {

		// arrange

		var session = createSession();
		var realm = mock(RealmModel.class);
		var client = mock(ClientModel.class);
		when(realm.addClient("events-client")).thenReturn(client);
		when(client.getClientId()).thenReturn("events-client");

		try (var clientManagers = mockConstruction(ClientManager.class)) {

			// act

			var secret = KeycloakUtils.ensureServiceAccountClient(session, realm, "events-client", "generated");

			// assert

			assertThat(secret).isEqualTo("generated");
			verify(clientManagers.constructed().getFirst()).enableServiceAccount(client);
		}

		verify(client).setClientId("events-client");
		verify(client).setSecret("generated");
		verify(client).setEnabled(true);
		verify(client).setProtocol("openid-connect");
		verify(client).setClientAuthenticatorType("client-secret");
		verify(client).setServiceAccountsEnabled(true);
		verify(client).setPublicClient(false);
		verify(client).setStandardFlowEnabled(false);
		verify(client).setDirectAccessGrantsEnabled(false);
		verify(client).getClientId();
		verifyNoMoreInteractions(client);
	}

	@Test
	public void shouldKeepTheStoredSecretOfAnExistingClient() {

		// arrange

		var session = createSession();
		var realm = mock(RealmModel.class);
		var client = mock(ClientModel.class);
		var serviceAccount = mock(UserModel.class);
		when(realm.getClientByClientId("events-client")).thenReturn(client);
		when(client.getSecret()).thenReturn("stored");
		when(client.isServiceAccountsEnabled()).thenReturn(true);
		when(session.users().getServiceAccount(client)).thenReturn(serviceAccount);

		try (var clientManagers = mockConstruction(ClientManager.class)) {

			// act

			var secret = KeycloakUtils.ensureServiceAccountClient(session, realm, "events-client", "generated");

			// assert

			assertThat(secret).isEqualTo("stored");
			assertThat(clientManagers.constructed()).isEmpty();
		}

		verify(client, never()).setSecret(anyString());
		verify(realm, never()).addClient(anyString());
	}

	@Test
	public void shouldStoreTheGeneratedSecretWhenAnExistingClientHasNone() {

		// arrange

		var session = createSession();
		var realm = mock(RealmModel.class);
		var client = mock(ClientModel.class);
		when(realm.getClientByClientId("events-client")).thenReturn(client);
		when(client.getSecret()).thenReturn("  ");

		// act

		var secret = KeycloakUtils.ensureServiceAccountClient(session, realm, "events-client", "generated");

		// assert

		assertThat(secret).isEqualTo("generated");
		verify(client).setSecret("generated");
	}

	@Test
	public void shouldFinishTheRegistrationThatEarlierVersionsLeftHalfwayOnKeycloak26() {

		// arrange

		var session = createSession();
		var realm = mock(RealmModel.class);
		var client = createHalfRegisteredClient(realm);
		var user = createAbandonedUser(session, realm);

		try (var clientManagers = mockConstruction(ClientManager.class)) {

			// act

			var secret = KeycloakUtils.ensureServiceAccountClient(session, realm, "events-client", "generated");

			// assert

			var clientManager = clientManagers.constructed().getFirst();
			var order = inOrder(user, clientManager);
			assertThat(secret).isEqualTo("stored");
			order.verify(user).setEnabled(true);
			order.verify(user).setServiceAccountClientLink("client-uuid");
			order.verify(clientManager).enableServiceAccount(client);
		}
	}

	@Test
	public void shouldUseTheAbandonedServiceAccountWhenItsClientWasDeleted() {

		// arrange

		var session = createSession();
		var realm = mock(RealmModel.class);
		var client = mock(ClientModel.class);
		var user = createAbandonedUser(session, realm);
		when(realm.addClient("events-client")).thenReturn(client);
		when(client.getId()).thenReturn("client-uuid");
		when(client.getClientId()).thenReturn("events-client");

		try (var clientManagers = mockConstruction(ClientManager.class)) {

			// act

			KeycloakUtils.ensureServiceAccountClient(session, realm, "events-client", "generated");

			// assert

			verify(user).setEnabled(true);
			verify(user).setServiceAccountClientLink("client-uuid");
			verify(clientManagers.constructed().getFirst()).enableServiceAccount(client);
		}
	}

	@Test
	public void shouldNotTurnTheAccountOfAVisitorIntoAServiceAccount() {

		// arrange

		var session = createSession();
		var realm = mock(RealmModel.class);
		var user = createAbandonedUser(session, realm);
		createHalfRegisteredClient(realm);
		when(user.isEnabled()).thenReturn(true);

		// act

		register(session, realm);

		// assert

		verify(user, never()).setEnabled(anyBoolean());
		verify(user, never()).setServiceAccountClientLink(any());
	}

	@Test
	public void shouldNotTurnABlockedAccountWithPasswordIntoAServiceAccount() {

		// arrange

		var session = createSession();
		var realm = mock(RealmModel.class);
		var user = createAbandonedUser(session, realm);
		createHalfRegisteredClient(realm);
		when(user.credentialManager().getStoredCredentialsStream()).thenAnswer(invocation -> Stream.of(new CredentialModel()));

		// act

		register(session, realm);

		// assert

		verify(user, never()).setEnabled(anyBoolean());
		verify(user, never()).setServiceAccountClientLink(any());
	}

	@Test
	public void shouldNotTurnABlockedAccountWithEmailIntoAServiceAccount() {

		// arrange

		var session = createSession();
		var realm = mock(RealmModel.class);
		var user = createAbandonedUser(session, realm);
		createHalfRegisteredClient(realm);
		when(user.getEmail()).thenReturn("visitor@example.com");

		// act

		register(session, realm);

		// assert

		verify(user, never()).setEnabled(anyBoolean());
		verify(user, never()).setServiceAccountClientLink(any());
	}

	@Test
	public void shouldNotTakeTheServiceAccountOfAnotherClient() {

		// arrange

		var session = createSession();
		var realm = mock(RealmModel.class);
		var user = createAbandonedUser(session, realm);
		createHalfRegisteredClient(realm);
		when(user.getServiceAccountClientLink()).thenReturn("other-client-uuid");

		// act

		register(session, realm);

		// assert

		verify(user, never()).setEnabled(anyBoolean());
		verify(user, never()).setServiceAccountClientLink(any());
	}

	@Test
	public void shouldNotGiveAServiceAccountToAClientWhereAnAdministratorSwitchedItOff() {

		// arrange

		var session = createSession();
		var realm = mock(RealmModel.class);
		var client = mock(ClientModel.class);
		when(realm.getClientByClientId("events-client")).thenReturn(client);
		when(client.getSecret()).thenReturn("stored");
		when(client.isServiceAccountsEnabled()).thenReturn(false);

		try (var clientManagers = mockConstruction(ClientManager.class)) {

			// act

			KeycloakUtils.ensureServiceAccountClient(session, realm, "events-client", "generated");

			// assert

			assertThat(clientManagers.constructed()).isEmpty();
		}

		verify(client, never()).setServiceAccountsEnabled(true);
	}

	@Test
	public void shouldThrowWhenSessionIsNull() {

		// arrange

		var realm = mock(RealmModel.class);

		// act

		var thrown = catchThrowable(() -> KeycloakUtils.ensureServiceAccountClient(null, realm, "events-client", "generated"));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("session is required");
	}

	@Test
	public void shouldThrowWhenRealmIsNull() {

		// arrange

		var session = createSession();

		// act

		var thrown = catchThrowable(() -> KeycloakUtils.ensureServiceAccountClient(session, null, "events-client", "generated"));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("realm is required");
	}

	@Test
	public void shouldThrowWhenClientIdIsBlank() {

		// arrange

		var session = createSession();
		var realm = mock(RealmModel.class);

		// act

		var thrown = catchThrowable(() -> KeycloakUtils.ensureServiceAccountClient(session, realm, " ", "generated"));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("clientId is required");
	}

	@Test
	public void shouldThrowWhenClientSecretIsBlank() {

		// arrange

		var session = createSession();
		var realm = mock(RealmModel.class);

		// act

		var thrown = catchThrowable(() -> KeycloakUtils.ensureServiceAccountClient(session, realm, "events-client", " "));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("clientSecret is required");
	}

	private static void register(KeycloakSession session, RealmModel realm) {
		try (var clientManagers = mockConstruction(ClientManager.class)) {
			KeycloakUtils.ensureServiceAccountClient(session, realm, "events-client", "generated");
		}
	}

	private static ClientModel createHalfRegisteredClient(RealmModel realm) {

		var client = mock(ClientModel.class);
		when(client.getId()).thenReturn("client-uuid");
		when(client.getClientId()).thenReturn("events-client");
		when(client.getSecret()).thenReturn("stored");
		when(client.isServiceAccountsEnabled()).thenReturn(true);
		when(realm.getClientByClientId("events-client")).thenReturn(client);

		return client;
	}

	private static UserModel createAbandonedUser(KeycloakSession session, RealmModel realm) {

		var user = mock(UserModel.class);
		var credentialManager = mock(SubjectCredentialManager.class);
		when(user.credentialManager()).thenReturn(credentialManager);
		when(credentialManager.getStoredCredentialsStream()).thenAnswer(invocation -> Stream.empty());
		when(session.users().getUserByUsername(realm, "service-account-events-client")).thenReturn(user);

		return user;
	}

	private static KeycloakSession createSession() {

		var session = mock(KeycloakSession.class);
		var users = mock(UserProvider.class);
		when(session.users()).thenReturn(users);

		return session;
	}
}
