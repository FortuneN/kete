package io.github.fortunen.kete.unittests.destinationconfigs.sqlserverservicebrokerdestinationconfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.HashMap;
import java.util.Map;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.destinations.sqlserverservicebroker.SqlserverServiceBrokerDestinationConfig;

public class initializeTests {

	private static Map<String, Object> createRequiredSettings() {
		return new HashMap<>(Map.of("kind", "sqlserver-service-broker", "host", "db.example", "database", "events", "username", "user", "from-service", "keycloak", "to-service", "keycloak-events"));
	}

	private static SqlserverServiceBrokerDestinationConfig createConfig(Map<String, Object> settings) {

		var config = new SqlserverServiceBrokerDestinationConfig();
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
		assertThat(config.getPort()).isEqualTo(1433);
		assertThat(config.getDatabase()).isEqualTo("events");
		assertThat(config.getFromService()).isEqualTo("keycloak");
		assertThat(config.getToService()).isEqualTo("keycloak-events");
		assertThat(config.isToServiceTemplated()).isFalse();
		assertThat(config.getContract()).isEqualTo("DEFAULT");
		assertThat(config.getMessageType()).isEqualTo("DEFAULT");
		assertThat(config.isMessageTypeTemplated()).isFalse();
		assertThat(config.getUsername()).isEqualTo("user");
		assertThat(config.getPassword()).isEmpty();
		assertThat(config.getClientName()).isEqualTo("kete");
		assertThat(config.getConnectionTimeoutSeconds()).isEqualTo(10);
		assertThat(config.getCommandTimeoutSeconds()).isEqualTo(10);
		assertThat(config.getConnectionMaterial().trustManager()).isNull();
		assertThat(config.getConnectionMaterial().verifyHostname()).isFalse();
		assertThat(config.getConnectionMaterial().properties()).containsEntry("encrypt", "false");
	}

	@Test
	public void shouldInitializeWithAllOptions() {

		// arrange

		var settings = createRequiredSettings();
		settings.put("host", " db.example ");
		settings.put("port", "14330");
		settings.put("database", " events ");
		settings.put("username", " user ");
		settings.put("password", " secret ");
		settings.put("client-name", " my-client ");
		settings.put("from-service", " my-keycloak ");
		settings.put("to-service", " events-${realmLowerCase} ");
		settings.put("contract", " my-contract ");
		settings.put("message-type", " ${kindLowerCase} ");
		settings.put("command-timeout-seconds", "7");
		settings.put("connection-timeout-seconds", "3");
		var config = createConfig(settings);

		// act

		config.initialize();

		// assert

		assertThat(config.getFromService()).isEqualTo("my-keycloak");
		assertThat(config.getToService()).isEqualTo("events-${realmLowerCase}");
		assertThat(config.isToServiceTemplated()).isTrue();
		assertThat(config.getContract()).isEqualTo("my-contract");
		assertThat(config.getMessageType()).isEqualTo("${kindLowerCase}");
		assertThat(config.isMessageTypeTemplated()).isTrue();
		assertThat(config.getPassword()).isEqualTo("secret");
		assertThat(config.getConnectionMaterial().properties())
			.containsEntry("user", "user")
			.containsEntry("password", "secret")
			.containsEntry("serverName", "db.example")
			.containsEntry("portNumber", "14330")
			.containsEntry("databaseName", "events")
			.containsEntry("applicationName", "my-client")
			.containsEntry("loginTimeout", "3")
			.containsEntry("socketTimeout", "12000");
	}

	@Test
	public void shouldUseTlsWhenEnabled() {

		// arrange

		var settings = createRequiredSettings();
		settings.put("tls.enabled", "true");
		settings.put("tls.verify-hostname", "true");
		var config = createConfig(settings);

		// act

		config.initialize();

		// assert

		assertThat(config.getPort()).isEqualTo(1433);
		assertThat(config.getConnectionMaterial().trustManager()).isNotNull();
		assertThat(config.getConnectionMaterial().verifyHostname()).isTrue();
		assertThat(config.getConnectionMaterial().properties()).containsEntry("encrypt", "true");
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
	public void shouldThrowWhenFromServiceIsMissing() {
		shouldThrowWhenMissing("from-service");
	}

	@Test
	public void shouldThrowWhenFromServiceIsBlank() {
		shouldThrow("from-service", "   ", "from-service is required");
	}

	@Test
	public void shouldThrowWhenToServiceIsMissing() {
		shouldThrowWhenMissing("to-service");
	}

	@Test
	public void shouldThrowWhenToServiceIsBlank() {
		shouldThrow("to-service", "   ", "to-service is required");
	}

	@Test
	public void shouldThrowWhenContractIsBlank() {
		shouldThrow("contract", "   ", "contract is required");
	}

	@Test
	public void shouldThrowWhenMessageTypeIsBlank() {
		shouldThrow("message-type", "   ", "message-type is required");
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

		var thrown = catchThrowable(() -> new SqlserverServiceBrokerDestinationConfig().initialize());

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("configuration is required");
	}
}
