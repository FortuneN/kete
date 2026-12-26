package io.github.fortunen.kete.utils;

import java.util.Optional;
import java.util.function.BiFunction;

import org.keycloak.common.constants.ServiceAccountConstants;
import org.keycloak.models.ClientModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.keycloak.models.utils.KeycloakModelUtils;
import org.keycloak.services.managers.ClientManager;
import org.keycloak.services.managers.RealmManager;

public final class KeycloakUtils {

	private KeycloakUtils() {}

	// runs the task in its own transaction, so a failure neither leaves half of its changes behind nor breaks the caller's transaction; empty when the realm does not exist

	public static <T> Optional<T> callInRealm(KeycloakSessionFactory sessionFactory, String realmName, BiFunction<KeycloakSession, RealmModel, T> task) {

		ValidationUtils.requireNonNull(sessionFactory, "sessionFactory is required");
		ValidationUtils.requireNonBlank(realmName, "realmName is required");
		ValidationUtils.requireNonNull(task, "task is required");

		return KeycloakModelUtils.runJobInTransactionWithResult(sessionFactory, session -> {

			var realm = session.realms().getRealmByName(realmName);

			if (ValidationUtils.isNull(realm)) {
				return Optional.empty();
			}

			// since keycloak 26 creating a user fails unless the session is bound to a realm

			session.getContext().setRealm(realm);

			return Optional.of(task.apply(session, realm));
		});
	}

	// returns the secret the client has afterwards: the stored one when the client already exists, because clients outlive restarts

	public static String ensureServiceAccountClient(KeycloakSession session, RealmModel realm, String clientId, String clientSecret) {

		ValidationUtils.requireNonNull(session, "session is required");
		ValidationUtils.requireNonNull(realm, "realm is required");
		ValidationUtils.requireNonBlank(clientId, "clientId is required");
		ValidationUtils.requireNonBlank(clientSecret, "clientSecret is required");

		var existingClient = realm.getClientByClientId(clientId);

		if (ValidationUtils.isNull(existingClient)) {
			createServiceAccountClient(session, realm, clientId, clientSecret);
			return clientSecret;
		}

		// up to version 2026.12.26.16.34 the registration stopped halfway on keycloak 26

		if (existingClient.isServiceAccountsEnabled() && ValidationUtils.isNull(session.users().getServiceAccount(existingClient))) {
			enableServiceAccount(session, realm, existingClient);
		}

		if (ValidationUtils.isBlank(existingClient.getSecret())) {
			existingClient.setSecret(clientSecret);
			return clientSecret;
		}

		return existingClient.getSecret();
	}

	private static void createServiceAccountClient(KeycloakSession session, RealmModel realm, String clientId, String clientSecret) {

		var client = realm.addClient(clientId);

		client.setClientId(clientId);
		client.setSecret(clientSecret);
		client.setEnabled(true);
		client.setServiceAccountsEnabled(true); // Enable client credentials grant
		client.setPublicClient(false); // Confidential client
		client.setDirectAccessGrantsEnabled(false);
		client.setStandardFlowEnabled(false);
		client.setProtocol("openid-connect");
		client.setClientAuthenticatorType("client-secret");

		enableServiceAccount(session, realm, client);
	}

	private static void enableServiceAccount(KeycloakSession session, RealmModel realm, ClientModel client) {

		var user = session.users().getUserByUsername(realm, ServiceAccountConstants.SERVICE_ACCOUNT_USER_PREFIX + client.getClientId());

		if (ValidationUtils.isNotNull(user) && isAbandonedServiceAccount(user)) {
			user.setEnabled(true);
			user.setServiceAccountClientLink(client.getId());
		}

		new ClientManager(new RealmManager(session)).enableServiceAccount(client);
	}

	// the user that a registration which stopped halfway left behind; the account of a person who took the name must never become a service account

	private static boolean isAbandonedServiceAccount(UserModel user) {
		return !user.isEnabled()
			&& ValidationUtils.isBlank(user.getServiceAccountClientLink())
			&& ValidationUtils.isBlank(user.getEmail())
			&& user.credentialManager().getStoredCredentialsStream().findAny().isEmpty();
	}
}
