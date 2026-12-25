package io.github.fortunen.kete.unittests.natsauthmaterial;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.fortunen.kete.NatsAuthMaterial;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class initializeTests {

	@TempDir
	Path tempDir;

	private final List<String> loggedMessages = new ArrayList<>();
	private final Logger logger = Logger.getLogger(NatsAuthMaterial.class.getName());
	private final Handler logHandler = new Handler() {

		@Override
		public void publish(LogRecord logRecord) {
			loggedMessages.add(logRecord.getMessage());
		}

		@Override
		public void flush() {}

		@Override
		public void close() {}
	};

	@BeforeEach
	void setUp() {
		logger.addHandler(logHandler);
	}

	@AfterEach
	void tearDown() {
		logger.removeHandler(logHandler);
	}

	@Test
	void shouldThrowWhenConfigurationIsNull() {

		// arrange

		var authMaterial = new NatsAuthMaterial();

		// act & assert

		assertThatThrownBy(() -> authMaterial.initialize(null))
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("configuration is required");
	}

	@Test
	void shouldThrowWhenAuthenticationMethodIsMissing() {

		// arrange

		var authMaterial = new NatsAuthMaterial();
		var config = new MapConfiguration(new HashMap<>());

		// act & assert

		assertThatThrownBy(() -> authMaterial.initialize(config))
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("authentication-method is required (none, username-and-password, token, nkey, credentials-file-path, credentials-file-text, credentials-file-base64)");
	}

	@Test
	void shouldThrowWhenAuthenticationMethodIsInvalid() {

		// arrange

		var authMaterial = new NatsAuthMaterial();
		var map = new HashMap<String, Object>();
		map.put("authentication-method", "invalid-method");
		var config = new MapConfiguration(map);

		// act & assert

		assertThatThrownBy(() -> authMaterial.initialize(config))
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("invalid authentication-method: invalid-method (valid values: none, username-and-password, token, nkey, credentials-file-path, credentials-file-text, credentials-file-base64)");
	}

	@Test
	void shouldInitializeWithAuthNone() {

		// arrange

		var authMaterial = new NatsAuthMaterial();
		var map = new HashMap<String, Object>();
		map.put("authentication-method", "none");
		var config = new MapConfiguration(map);

		// act

		authMaterial.initialize(config);

		// assert

		assertThat(authMaterial.getAuthenticationMethod()).isEqualTo("none");
	}

	@Test
	void shouldInitializeWithUsernameAndPassword() {

		// arrange

		var authMaterial = new NatsAuthMaterial();
		var map = new HashMap<String, Object>();
		map.put("authentication-method", "username-and-password");
		map.put("username", "testuser");
		map.put("password", "testpass");
		var config = new MapConfiguration(map);

		// act

		authMaterial.initialize(config);

		// assert

		assertThat(authMaterial.getAuthenticationMethod()).isEqualTo("username-and-password");
		assertThat(authMaterial.getUsername()).isEqualTo("testuser");
		assertThat(authMaterial.getPassword()).isEqualTo("testpass");
	}

	@Test
	void shouldThrowWhenUsernameIsMissing() {

		// arrange

		var authMaterial = new NatsAuthMaterial();
		var map = new HashMap<String, Object>();
		map.put("authentication-method", "username-and-password");
		map.put("password", "testpass");
		var config = new MapConfiguration(map);

		// act & assert

		assertThatThrownBy(() -> authMaterial.initialize(config))
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("username is required when authentication-method is username-and-password");
	}

	@Test
	void shouldThrowWhenPasswordIsMissing() {

		// arrange

		var authMaterial = new NatsAuthMaterial();
		var map = new HashMap<String, Object>();
		map.put("authentication-method", "username-and-password");
		map.put("username", "testuser");
		var config = new MapConfiguration(map);

		// act & assert

		assertThatThrownBy(() -> authMaterial.initialize(config))
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("password is required when authentication-method is username-and-password");
	}

	@Test
	void shouldInitializeWithToken() {

		// arrange

		var authMaterial = new NatsAuthMaterial();
		var map = new HashMap<String, Object>();
		map.put("authentication-method", "token");
		map.put("token", "my-secret-token");
		var config = new MapConfiguration(map);

		// act

		authMaterial.initialize(config);

		// assert

		assertThat(authMaterial.getAuthenticationMethod()).isEqualTo("token");
		assertThat(authMaterial.getToken()).isEqualTo("my-secret-token");
	}

	@Test
	void shouldThrowWhenTokenIsMissing() {

		// arrange

		var authMaterial = new NatsAuthMaterial();
		var map = new HashMap<String, Object>();
		map.put("authentication-method", "token");
		var config = new MapConfiguration(map);

		// act & assert

		assertThatThrownBy(() -> authMaterial.initialize(config))
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("token is required when authentication-method is token");
	}

	@Test
	void shouldInitializeWithNKey() {

		// arrange

		var authMaterial = new NatsAuthMaterial();
		var map = new HashMap<String, Object>();
		map.put("authentication-method", "nkey");
		map.put("nkey-seed", "SUACSSL3UAHUDXKFSNVUZRF5UHPMWZ6BFDTJ7M6USDXIEDNPPQYYYCU3VY");
		var config = new MapConfiguration(map);

		// act

		authMaterial.initialize(config);

		// assert

		assertThat(authMaterial.getAuthenticationMethod()).isEqualTo("nkey");
		assertThat(authMaterial.getNkeySeed()).isEqualTo("SUACSSL3UAHUDXKFSNVUZRF5UHPMWZ6BFDTJ7M6USDXIEDNPPQYYYCU3VY");
	}

	@Test
	void shouldThrowWhenNkeySeedIsMissing() {

		// arrange

		var authMaterial = new NatsAuthMaterial();
		var map = new HashMap<String, Object>();
		map.put("authentication-method", "nkey");
		var config = new MapConfiguration(map);

		// act & assert

		assertThatThrownBy(() -> authMaterial.initialize(config))
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("nkey-seed is required when authentication-method is nkey");
	}

	@Test
	void shouldInitializeWithCredentialsFileText() {

		// arrange

		var authMaterial = new NatsAuthMaterial();
		var credsContent = "-----BEGIN NATS USER JWT-----\neyJ0eXAiOiJKV1QiLCJhbGciOiJlZDI1NTE5LW5rZXkifQ.eyJqdGkiOiJBQkNERUYiLCJpYXQiOjE3MDQwNjcyMDAsImlzcyI6IkFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQSIsInN1YiI6IlVBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQSIsIm5hdHMiOnt9fQ.SIGNATURE\n------END NATS USER JWT------\n-----BEGIN USER NKEY SEED-----\nSUACSSL3UAHUDXKFSNVUZRF5UHPMWZ6BFDTJ7M6USDXIEDNPPQYYYCU3VY\n------END USER NKEY SEED------";
		var map = new HashMap<String, Object>();
		map.put("authentication-method", "credentials-file-text");
		map.put("credentials-file-text", credsContent);
		var config = new MapConfiguration(map);

		// act

		authMaterial.initialize(config);

		// assert

		assertThat(authMaterial.getAuthenticationMethod()).isEqualTo("credentials-file-text");
		assertThat(authMaterial.getCredentialsFileContent()).isEqualTo(credsContent);
	}

	@Test
	void shouldThrowWhenCredentialsFileTextIsMissing() {

		// arrange

		var authMaterial = new NatsAuthMaterial();
		var map = new HashMap<String, Object>();
		map.put("authentication-method", "credentials-file-text");
		var config = new MapConfiguration(map);

		// act & assert

		assertThatThrownBy(() -> authMaterial.initialize(config))
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("credentials-file-text is required when authentication-method is credentials-file-text");
	}

	@Test
	void shouldInitializeWithCredentialsFileBase64() {

		// arrange

		var authMaterial = new NatsAuthMaterial();
		var credsContent = "-----BEGIN NATS USER JWT-----\neyJ0eXAiOiJKV1QiLCJhbGciOiJlZDI1NTE5LW5rZXkifQ.eyJqdGkiOiJBQkNERUYiLCJpYXQiOjE3MDQwNjcyMDAsImlzcyI6IkFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQSIsInN1YiI6IlVBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQSIsIm5hdHMiOnt9fQ.SIGNATURE\n------END NATS USER JWT------\n-----BEGIN USER NKEY SEED-----\nSUACSSL3UAHUDXKFSNVUZRF5UHPMWZ6BFDTJ7M6USDXIEDNPPQYYYCU3VY\n------END USER NKEY SEED------";
		var credsBase64 = Base64.getEncoder().encodeToString(credsContent.getBytes(StandardCharsets.UTF_8));
		var map = new HashMap<String, Object>();
		map.put("authentication-method", "credentials-file-base64");
		map.put("credentials-file-base64", credsBase64);
		var config = new MapConfiguration(map);

		// act

		authMaterial.initialize(config);

		// assert

		assertThat(authMaterial.getAuthenticationMethod()).isEqualTo("credentials-file-base64");
		assertThat(authMaterial.getCredentialsFileContent()).isEqualTo(credsContent);
	}

	@Test
	void shouldThrowWhenCredentialsFileBase64IsMissing() {

		// arrange

		var authMaterial = new NatsAuthMaterial();
		var map = new HashMap<String, Object>();
		map.put("authentication-method", "credentials-file-base64");
		var config = new MapConfiguration(map);

		// act & assert

		assertThatThrownBy(() -> authMaterial.initialize(config))
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("credentials-file-base64 is required when authentication-method is credentials-file-base64");
	}

	@Test
	void shouldThrowWhenCredentialsFilePathIsMissing() {

		// arrange

		var authMaterial = new NatsAuthMaterial();
		var map = new HashMap<String, Object>();
		map.put("authentication-method", "credentials-file-path");
		var config = new MapConfiguration(map);

		// act & assert

		assertThatThrownBy(() -> authMaterial.initialize(config))
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("credentials-file-path is required when authentication-method is credentials-file-path");
	}

	@Test
	void shouldWarnAboutExpiringCredentialsFromEverySource() throws Exception {

		// arrange

		var credentials = createCredentials("{\"exp\":" + Instant.now().plus(Duration.ofHours(10 * 24 + 1)).getEpochSecond() + "}");
		var file = Files.writeString(tempDir.resolve("user.creds"), credentials);

		// act

		initialize("credentials-file-path", file.toString());
		initialize("credentials-file-text", credentials);
		initialize("credentials-file-base64", Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8)));

		// assert

		var warning = "NATS JWT expires in 10 days. Consider using a longer-lived JWT for background services.";
		assertThat(loggedMessages).containsExactly(warning, warning, warning);
	}

	@Test
	void shouldWarnFromThirtyDaysBeforeExpiry() {

		// arrange

		var thirtyDaysLeft = createCredentials("{\"exp\":" + Instant.now().plus(Duration.ofHours(30 * 24 + 1)).getEpochSecond() + "}");
		var thirtyOneDaysLeft = createCredentials("{\"exp\":" + Instant.now().plus(Duration.ofHours(31 * 24 + 1)).getEpochSecond() + "}");

		// act

		initialize("credentials-file-text", thirtyDaysLeft);
		initialize("credentials-file-text", thirtyOneDaysLeft);

		// assert

		assertThat(loggedMessages).containsExactly("NATS JWT expires in 30 days. Consider using a longer-lived JWT for background services.");
	}

	@Test
	void shouldWarnWhenCredentialsExpireToday() {

		// arrange

		var credentials = createCredentials("{\"exp\":" + Instant.now().plus(Duration.ofHours(3)).getEpochSecond() + "}");

		// act

		initialize("credentials-file-text", credentials);

		// assert

		assertThat(loggedMessages).containsExactly("NATS JWT expires TODAY. Consider using a longer-lived JWT for background services.");
	}

	@Test
	void shouldWarnWhenCredentialsHaveExpired() {

		// arrange

		var credentials = createCredentials("{\"exp\":" + Instant.now().minus(Duration.ofHours(5 * 24 + 1)).getEpochSecond() + "}");

		// act

		initialize("credentials-file-text", credentials);

		// assert

		assertThat(loggedMessages).containsExactly("NATS JWT has EXPIRED 5 days ago. Authentication will fail.");
	}

	@Test
	void shouldWarnThatCredentialsHaveExpiredWithinTheLastDay() {

		// arrange

		var credentials = createCredentials("{\"exp\":" + Instant.now().minus(Duration.ofHours(3)).getEpochSecond() + "}");

		// act

		initialize("credentials-file-text", credentials);

		// assert

		assertThat(loggedMessages).containsExactly("NATS JWT has EXPIRED 0 days ago. Authentication will fail.");
	}

	@Test
	void shouldStaySilentWhenCredentialsDoNotExpire() {

		// act

		initialize("credentials-file-text", createCredentials("{\"name\":\"kete\"}"));
		initialize("credentials-file-text", "-----BEGIN USER NKEY SEED-----\nSUACSSL3UAHUDXKFSNVUZRF5UHPMWZ6BFDTJ7M6USDXIEDNPPQYYYCU3VY\n------END USER NKEY SEED------");

		// assert

		assertThat(loggedMessages).isEmpty();
	}

	@Test
	void shouldKeepCredentialsWhoseExpiryCannotBeRead() {

		// arrange

		var credentials = createCredentials("not json");

		// act

		var authMaterial = initialize("credentials-file-text", credentials);

		// assert

		assertThat(authMaterial.getCredentialsFileContent()).isEqualTo(credentials);
		assertThat(loggedMessages).singleElement().asString().startsWith("Failed to parse JWT expiry from credentials file: ");
	}

	private static NatsAuthMaterial initialize(String authenticationMethod, String credentials) {

		var map = new HashMap<String, Object>();
		map.put("authentication-method", authenticationMethod);
		map.put(authenticationMethod, credentials);

		var authMaterial = new NatsAuthMaterial();
		authMaterial.initialize(new MapConfiguration(map));

		return authMaterial;
	}

	private static String createCredentials(String claims) {

		var encoder = Base64.getUrlEncoder().withoutPadding();
		var jwt = encoder.encodeToString("{\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8)) + "." + encoder.encodeToString(claims.getBytes(StandardCharsets.UTF_8)) + ".signature";

		return "-----BEGIN NATS USER JWT-----\n" + jwt + "\n------END NATS USER JWT------\n\n-----BEGIN USER NKEY SEED-----\nSUACSSL3UAHUDXKFSNVUZRF5UHPMWZ6BFDTJ7M6USDXIEDNPPQYYYCU3VY\n------END USER NKEY SEED------";
	}
}
