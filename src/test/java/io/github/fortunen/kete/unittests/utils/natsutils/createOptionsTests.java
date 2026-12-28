package io.github.fortunen.kete.unittests.utils.natsutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

import java.net.URI;
import java.time.Duration;
import java.util.Map;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.NatsAuthMaterial;
import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.testutils.FakeNats;
import io.github.fortunen.kete.utils.JsonUtils;
import io.github.fortunen.kete.utils.NatsUtils;
import io.nats.client.Nats;

public class createOptionsTests {

	private static final String[] SERVERS = { "nats://a.example:4222" };

	private static TlsMaterial tlsDisabled() {
		return TlsMaterial.builder().build();
	}

	private static NatsAuthMaterial createAuthMaterial(Map<String, Object> settings) {

		var authMaterial = new NatsAuthMaterial();
		authMaterial.initialize(new MapConfiguration(settings));

		return authMaterial;
	}

	@Test
	public void shouldUseEverySetting() {

		// act

		var options = NatsUtils.createOptions(SERVERS, 5, 30, "keycloak", createAuthMaterial(Map.of("authentication-method", "none")), tlsDisabled());

		// assert

		assertThat(options.getServers()).containsExactly(URI.create("nats://a.example:4222"));
		assertThat(options.getConnectionTimeout()).isEqualTo(Duration.ofSeconds(5));
		assertThat(options.getPingInterval()).isEqualTo(Duration.ofSeconds(30));
		assertThat(options.getConnectionName()).isEqualTo("keycloak");
		assertThat(options.getMaxReconnect()).isEqualTo(-1);
		assertThat(options.getReconnectBufferSize()).isZero();
		assertThat(options.isTlsVerifyHostname()).isFalse();
		assertThat(options.getSslContext()).isNull();
		assertThat(options.getUsernameChars()).isNull();
		assertThat(options.getPasswordChars()).isNull();
		assertThat(options.getTokenChars()).isNull();
		assertThat(options.getAuthHandler()).isNull();
	}

	@Test
	public void shouldLogInWithTheCredentials() throws Exception {

		// arrange

		var authMaterial = createAuthMaterial(Map.of("authentication-method", "username-and-password", "username", "al\"ice\\", "password", "é日 secret"));

		try (var nats = new FakeNats(subject -> null)) {

			var options = NatsUtils.createOptions(new String[] { nats.getUrl() }, 5, 30, "keycloak", authMaterial, tlsDisabled());

			// act

			var connection = Nats.connect(options);

			// assert

			var login = JsonUtils.parseJson(nats.getLogin());
			assertThat(login.get("name").asText()).isEqualTo("keycloak");
			assertThat(login.get("user").asText()).isEqualTo("al\"ice\\");
			assertThat(login.get("pass").asText()).isEqualTo("é日 secret");
			assertThat(login.has("auth_token")).isFalse();
			assertThat(login.get("headers").asBoolean()).isTrue();

			// cleanup

			connection.close();
		}
	}

	@Test
	public void shouldLogInWithTheToken() throws Exception {

		// arrange

		var authMaterial = createAuthMaterial(Map.of("authentication-method", "token", "token", "s3cr\"et"));

		try (var nats = new FakeNats(subject -> null)) {

			var options = NatsUtils.createOptions(new String[] { nats.getUrl() }, 5, 30, "keycloak", authMaterial, tlsDisabled());

			// act

			var connection = Nats.connect(options);

			// assert

			var login = JsonUtils.parseJson(nats.getLogin());
			assertThat(login.get("auth_token").asText()).isEqualTo("s3cr\"et");
			assertThat(login.has("user")).isFalse();
			assertThat(login.has("pass")).isFalse();

			// cleanup

			connection.close();
		}
	}

	@Test
	public void shouldPassOnWhyTheCredentialsCannotBeUsed() {

		// arrange

		var authMaterial = mock(NatsAuthMaterial.class);
		var failure = new IllegalArgumentException("Invalid credentials file");
		doThrow(failure).when(authMaterial).applyTo(any());

		// act

		var thrown = catchThrowable(() -> NatsUtils.createOptions(SERVERS, 5, 30, "keycloak", authMaterial, tlsDisabled()));

		// assert

		assertThat(thrown).isSameAs(failure);
	}

	@Test
	public void shouldThrowWhenAuthMaterialNull() {

		// act

		var thrown = catchThrowable(() -> NatsUtils.createOptions(SERVERS, 5, 30, "keycloak", null, tlsDisabled()));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("authMaterial is required");
	}

	@Test
	public void shouldThrowWhenAnotherSettingIsMissing() {

		// arrange

		var authMaterial = createAuthMaterial(Map.of("authentication-method", "none"));

		// act

		var serversMissing = catchThrowable(() -> NatsUtils.createOptions(null, 5, 30, "keycloak", authMaterial, tlsDisabled()));
		var connectionNameMissing = catchThrowable(() -> NatsUtils.createOptions(SERVERS, 5, 30, null, authMaterial, tlsDisabled()));
		var tlsMissing = catchThrowable(() -> NatsUtils.createOptions(SERVERS, 5, 30, "keycloak", authMaterial, null));

		// assert

		assertThat(serversMissing).isInstanceOf(IllegalStateException.class).hasMessage("servers is required");
		assertThat(connectionNameMissing).isInstanceOf(IllegalStateException.class).hasMessage("connectionName is required");
		assertThat(tlsMissing).isInstanceOf(IllegalStateException.class).hasMessage("tls is required");
	}
}
