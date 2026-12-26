package io.github.fortunen.kete.unittests.oauthmaterial;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

import io.github.fortunen.kete.OAuthMaterial;
import io.github.fortunen.kete.OAuthMaterial.OAuthMode;
import io.github.fortunen.kete.utils.KeycloakUtils;
import java.net.URI;
import java.util.HashMap;
import java.util.Optional;
import java.util.function.BiFunction;
import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.Test;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.models.RealmModel;

class registerInternalClientTests {

	@Test
	void shouldThrowWhenSessionIsNull() {

		// arrange

		var map = new HashMap<String, Object>();
		map.put("enabled", "true");
		map.put("mode", "internal");
		map.put("realm", "test-realm");
		var config = new MapConfiguration(map);

		var oauth = OAuthMaterial.builder()
			.withConfiguration(config)
			.build();

		// act & assert

		assertThatThrownBy(() -> oauth.registerInternalClient(null))
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("session is required");
	}

	@Test
	void shouldReturnTrueWhenNotEnabled() {

		// arrange

		var oauth = OAuthMaterial.builder()
			.withEnabled(false)
			.build();

		var session = mock(KeycloakSession.class);

		// act

		var result = oauth.registerInternalClient(session);

		// assert

		assertThat(result)
			.as("Should return true when OAuth is not enabled (nothing to register)")
			.isTrue();
	}

	@Test
	void shouldReturnTrueWhenExternalMode() {

		// arrange

		var oauth = OAuthMaterial.builder()
			.withEnabled(true)
			.withMode(OAuthMode.EXTERNAL)
			.withTokenUri(URI.create("http://localhost/token"))
			.withClientId("test-client")
			.withClientSecret("test-secret")
			.build();

		var session = mock(KeycloakSession.class);

		// act

		var result = oauth.registerInternalClient(session);

		// assert

		assertThat(result)
			.as("Should return true when external mode (nothing to register internally)")
			.isTrue();
	}

	@Test
	void shouldReturnTrueWhenAlreadyRegistered() {

		// arrange

		var map = new HashMap<String, Object>();
		map.put("enabled", "true");
		map.put("mode", "internal");
		map.put("realm", "test-realm");
		var config = new MapConfiguration(map);

		var oauth = OAuthMaterial.builder()
			.withConfiguration(config)
			.build();

		oauth.markClientRegistered(); // Already registered

		var session = mock(KeycloakSession.class);

		// act

		var result = oauth.registerInternalClient(session);

		// assert

		assertThat(result)
			.as("Should return true when client is already registered")
			.isTrue();
	}

	@Test
	void shouldReturnFalseWhenRealmNotFound() {

		// arrange

		var oauth = createInternalMaterial();
		var generatedSecret = oauth.getClientSecret().getValue();
		var sessionFactory = mock(KeycloakSessionFactory.class);
		var session = createSession(sessionFactory);

		try (var keycloakUtils = mockStatic(KeycloakUtils.class)) {

			keycloakUtils.when(() -> KeycloakUtils.callInRealm(eq(sessionFactory), eq("test-realm"), any())).thenReturn(Optional.empty());

			// act

			var result = oauth.registerInternalClient(session);

			// assert

			assertThat(result).isFalse();
		}

		assertThat(oauth.isClientRegistered()).isFalse();
		assertThat(oauth.requiresClientRegistration()).isTrue();
		assertThat(oauth.getClientSecret().getValue()).isEqualTo(generatedSecret);
	}

	@Test
	void shouldUseTheSecretTheClientHasAfterwards() {

		// arrange

		var oauth = createInternalMaterial();
		var generatedSecret = oauth.getClientSecret().getValue();
		var sessionFactory = mock(KeycloakSessionFactory.class);
		var session = createSession(sessionFactory);
		var realmSession = mock(KeycloakSession.class);
		var realm = mock(RealmModel.class);

		try (var keycloakUtils = mockStatic(KeycloakUtils.class)) {

			keycloakUtils.when(() -> KeycloakUtils.ensureServiceAccountClient(realmSession, realm, "kete-oauth-client", generatedSecret)).thenReturn("stored-secret");
			keycloakUtils.when(() -> KeycloakUtils.callInRealm(eq(sessionFactory), eq("test-realm"), any()))
				.thenAnswer(invocation -> Optional.of(invocation.<BiFunction<KeycloakSession, RealmModel, String>>getArgument(2).apply(realmSession, realm)));

			// act

			var result = oauth.registerInternalClient(session);

			// assert

			assertThat(result).isTrue();
		}

		assertThat(oauth.isClientRegistered()).isTrue();
		assertThat(oauth.requiresClientRegistration()).isFalse();
		assertThat(oauth.getClientSecret().getValue()).isEqualTo("stored-secret");
		assertThat(oauth.getAutoRegisteredClientSecret()).isEqualTo("stored-secret");
	}

	@Test
	void shouldFindTheClientThatAnotherClusterNodeRegisteredAtTheSameMoment() {

		// arrange

		var oauth = createInternalMaterial();
		var sessionFactory = mock(KeycloakSessionFactory.class);
		var session = createSession(sessionFactory);

		try (var keycloakUtils = mockStatic(KeycloakUtils.class)) {

			keycloakUtils.when(() -> KeycloakUtils.callInRealm(eq(sessionFactory), eq("test-realm"), any()))
				.thenThrow(new IllegalStateException("Duplicate resource error"))
				.thenReturn(Optional.of("secret-of-the-other-node"));

			// act

			var result = oauth.registerInternalClient(session);

			// assert

			assertThat(result).isTrue();
		}

		assertThat(oauth.isClientRegistered()).isTrue();
		assertThat(oauth.getClientSecret().getValue()).isEqualTo("secret-of-the-other-node");
	}

	@Test
	void shouldReturnFalseWhenTheSecondAttemptFailsToo() {

		// arrange

		var oauth = createInternalMaterial();
		var generatedSecret = oauth.getClientSecret().getValue();
		var sessionFactory = mock(KeycloakSessionFactory.class);
		var session = createSession(sessionFactory);

		try (var keycloakUtils = mockStatic(KeycloakUtils.class)) {

			keycloakUtils.when(() -> KeycloakUtils.callInRealm(eq(sessionFactory), eq("test-realm"), any())).thenThrow(new IllegalStateException("creation failed"));

			// act

			var result = oauth.registerInternalClient(session);

			// assert

			assertThat(result).isFalse();
			keycloakUtils.verify(() -> KeycloakUtils.callInRealm(eq(sessionFactory), eq("test-realm"), any()), times(2));
		}

		assertThat(oauth.isClientRegistered()).isFalse();
		assertThat(oauth.getClientSecret().getValue()).isEqualTo(generatedSecret);
	}

	private static OAuthMaterial createInternalMaterial() {

		var map = new HashMap<String, Object>();
		map.put("enabled", "true");
		map.put("mode", "internal");
		map.put("realm", "test-realm");

		return OAuthMaterial.builder().withConfiguration(new MapConfiguration(map)).build();
	}

	private static KeycloakSession createSession(KeycloakSessionFactory sessionFactory) {

		var session = mock(KeycloakSession.class);
		when(session.getKeycloakSessionFactory()).thenReturn(sessionFactory);

		return session;
	}
}
