package io.github.fortunen.kete.unittests.destinationconfigs.postgresqlnotifydestinationconfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.HashMap;
import java.util.Map;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.destinations.postgresqlnotify.PostgresqlNotifyDestinationConfig;

public class initializeTests {

	private static Map<String, Object> createRequiredSettings() {
		return new HashMap<>(Map.of("kind", "postgresql-notify", "host", "db.example", "database", "events", "username", "user", "channel", "keycloak_events"));
	}

	private static PostgresqlNotifyDestinationConfig createConfig(Map<String, Object> settings) {

		var config = new PostgresqlNotifyDestinationConfig();
		config.setConfiguration(new MapConfiguration(settings));

		return config;
	}

	private static void shouldThrow(String key, Object value, String message) {

		// arrange

		var settings = createRequiredSettings();
		settings.put(key, value);

		// act

		var thrown = catchThrowable(() -> createConfig(settings).initialize());

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage(message);
	}

	private static void shouldThrowWhenMissing(String key) {

		// arrange

		var settings = createRequiredSettings();
		settings.remove(key);

		// act

		var thrown = catchThrowable(() -> createConfig(settings).initialize());

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage(key + " is required");
	}

	@Test
	public void shouldUseTheDefaults() {

		// arrange

		var config = createConfig(createRequiredSettings());

		// act

		config.initialize();

		// assert

		assertThat(config.getHost()).isEqualTo("db.example");
		assertThat(config.getPort()).isEqualTo(5432);
		assertThat(config.getDatabase()).isEqualTo("events");
		assertThat(config.getChannel()).isEqualTo("keycloak_events");
		assertThat(config.isChannelTemplated()).isFalse();
		assertThat(config.getUsername()).isEqualTo("user");
		assertThat(config.getPassword()).isEmpty();
		assertThat(config.getClientName()).isEqualTo("kete");
		assertThat(config.getConnectionTimeoutSeconds()).isEqualTo(10);
		assertThat(config.getCommandTimeoutSeconds()).isEqualTo(10);
		assertThat(config.getConnectionMaterial().url()).isEqualTo("jdbc:postgresql://db.example:5432/events");
		assertThat(config.getConnectionMaterial().socketFactory()).isNull();
	}

	@Test
	public void shouldInitializeWithAllOptions() {

		// arrange

		var settings = createRequiredSettings();
		settings.put("host", " db.example ");
		settings.put("port", "6432");
		settings.put("database", " events ");
		settings.put("username", " user ");
		settings.put("password", " secret ");
		settings.put("client-name", " my-client ");
		settings.put("channel", " events-${realmLowerCase} ");
		settings.put("command-timeout-seconds", "7");
		settings.put("connection-timeout-seconds", "3");
		var config = createConfig(settings);

		// act

		config.initialize();

		// assert

		assertThat(config.getChannel()).isEqualTo("events-${realmLowerCase}");
		assertThat(config.isChannelTemplated()).isTrue();
		assertThat(config.getPassword()).isEqualTo("secret");
		assertThat(config.getConnectionMaterial().url()).isEqualTo("jdbc:postgresql://db.example:6432/events");
		assertThat(config.getConnectionMaterial().properties())
			.containsEntry("user", "user")
			.containsEntry("password", "secret")
			.containsEntry("ApplicationName", "my-client")
			.containsEntry("loginTimeout", "3")
			.containsEntry("socketTimeout", "12");
	}

	@Test
	public void shouldUseTlsWhenEnabled() {

		// arrange

		var settings = createRequiredSettings();
		settings.put("tls.enabled", "true");
		var config = createConfig(settings);

		// act

		config.initialize();

		// assert

		assertThat(config.getPort()).isEqualTo(5432);
		assertThat(config.getConnectionMaterial().socketFactory()).isNotNull();
		assertThat(config.getConnectionMaterial().properties()).containsEntry("sslmode", "require");
	}

	@Test
	public void shouldAcceptTimeoutsOfZero() {

		// arrange

		var settings = createRequiredSettings();
		settings.put("command-timeout-seconds", "0");
		settings.put("connection-timeout-seconds", "0");
		var config = createConfig(settings);

		// act

		config.initialize();

		// assert

		assertThat(config.getCommandTimeoutSeconds()).isZero();
		assertThat(config.getConnectionTimeoutSeconds()).isZero();
	}

	@Test
	public void shouldNotShowThePassword() {

		// arrange

		var settings = createRequiredSettings();
		settings.put("password", "top-secret");
		var config = createConfig(settings);
		config.initialize();

		// act

		var text = config.toString();

		// assert

		assertThat(text).contains("db.example").doesNotContain("top-secret");
	}

	@Test
	public void shouldThrowWhenHostIsMissing() {
		shouldThrowWhenMissing("host");
	}

	@Test
	public void shouldThrowWhenHostIsBlank() {
		shouldThrow("host", "   ", "host is required");
	}

	@Test
	public void shouldThrowWhenDatabaseIsMissing() {
		shouldThrowWhenMissing("database");
	}

	@Test
	public void shouldThrowWhenDatabaseIsBlank() {
		shouldThrow("database", "   ", "database is required");
	}

	@Test
	public void shouldThrowWhenUsernameIsMissing() {
		shouldThrowWhenMissing("username");
	}

	@Test
	public void shouldThrowWhenUsernameIsBlank() {
		shouldThrow("username", "   ", "username is required");
	}

	@Test
	public void shouldThrowWhenChannelIsMissing() {
		shouldThrowWhenMissing("channel");
	}

	@Test
	public void shouldThrowWhenChannelIsBlank() {
		shouldThrow("channel", "   ", "channel is required");
	}

	@Test
	public void shouldThrowWhenPortIsNegative() {
		shouldThrow("port", "-1", "port must be between 1 and 65535");
	}

	@Test
	public void shouldThrowWhenPortExceedsMax() {
		shouldThrow("port", "65536", "port must be between 1 and 65535");
	}

	@Test
	public void shouldThrowWhenCommandTimeoutIsNegative() {
		shouldThrow("command-timeout-seconds", "-1", "command-timeout-seconds must be non-negative");
	}

	@Test
	public void shouldThrowWhenConnectionTimeoutIsNegative() {
		shouldThrow("connection-timeout-seconds", "-1", "connection-timeout-seconds must be non-negative");
	}

	@Test
	public void shouldThrowWhenConfigurationNull() {

		// act

		var thrown = catchThrowable(() -> new PostgresqlNotifyDestinationConfig().initialize());

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("configuration is required");
	}
}
