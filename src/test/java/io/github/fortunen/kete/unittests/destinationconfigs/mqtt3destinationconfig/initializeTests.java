package io.github.fortunen.kete.unittests.destinationconfigs.mqtt3destinationconfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.HashMap;
import java.util.Map;
import javax.net.ssl.SSLSocketFactory;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.destinations.mqtt3.Mqtt3DestinationConfig;

public class initializeTests {

	// =========================================================================
	// Required Fields - Host
	// =========================================================================

	@Test
	public void shouldThrowWhenHostIsMissing() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"topic", "test-topic"
		)));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("host is required");
	}

	@Test
	public void shouldThrowWhenHostIsEmpty() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "",
			"topic", "test-topic"
		)));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("host is required");
	}

	@Test
	public void shouldThrowWhenHostIsBlank() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "   ",
			"topic", "test-topic"
		)));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("host is required");
	}

	// =========================================================================
	// Required Fields - Topic
	// =========================================================================

	@Test
	public void shouldThrowWhenTopicIsMissing() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost"
		)));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("topic is required");
	}

	@Test
	public void shouldThrowWhenTopicIsEmpty() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", ""
		)));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("topic is required");
	}

	@Test
	public void shouldThrowWhenTopicIsBlank() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "   "
		)));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("topic is required");
	}

	// =========================================================================
	// Transport Type
	// =========================================================================

	@Test
	public void shouldDefaultToTcpTransportType() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getTransportType()).isEqualTo("tcp");
	}

	@Test
	public void shouldAcceptWebsocketTransportType() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic",
			"transport-type", "websocket"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getTransportType()).isEqualTo("websocket");
	}

	@Test
	public void shouldThrowWhenTransportTypeIsInvalid() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic",
			"transport-type", "invalid"
		)));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("transport-type must be 'tcp' or 'websocket'");
	}

	@Test
	public void shouldNormalizeTransportTypeToLowerCase() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic",
			"transport-type", "TCP"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getTransportType()).isEqualTo("tcp");
	}

	// =========================================================================
	// Port - Defaults Based on Transport Type and TLS
	// =========================================================================

	@Test
	public void shouldUseDefaultTcpPortWhenTlsDisabled() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getPort()).isEqualTo(1883);
	}

	@Test
	public void shouldUseDefaultTlsPortWhenTlsEnabled() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic",
			"tls.enabled", "true"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getPort()).isEqualTo(8883);
	}

	@Test
	public void shouldUseDefaultWsPortWhenWebSocketAndTlsDisabled() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic",
			"transport-type", "websocket"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getPort()).isEqualTo(8000);
	}

	@Test
	public void shouldUseDefaultWssPortWhenWebSocketAndTlsEnabled() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic",
			"transport-type", "websocket",
			"tls.enabled", "true"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getPort()).isEqualTo(443);
	}

	@Test
	public void shouldUseCustomPort() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic",
			"port", "11883"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getPort()).isEqualTo(11883);
	}

	// =========================================================================
	// Port - Validation
	// =========================================================================

	@Test
	public void shouldThrowWhenPortIsZero() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic",
			"port", "0"
		)));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("port must be between 1 and 65535");
	}

	@Test
	public void shouldThrowWhenPortIsNegative() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic",
			"port", "-1"
		)));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("port must be between 1 and 65535");
	}

	@Test
	public void shouldThrowWhenPortIsTooLarge() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic",
			"port", "65536"
		)));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("port must be between 1 and 65535");
	}

	@Test
	public void shouldAcceptMinimumPort() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic",
			"port", "1"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getPort()).isEqualTo(1);
	}

	@Test
	public void shouldAcceptMaximumPort() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic",
			"port", "65535"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getPort()).isEqualTo(65535);
	}

	// =========================================================================
	// URL Construction
	// =========================================================================

	@Test
	public void shouldConstructTcpUrlWhenTlsDisabled() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getUrl()).isEqualTo("tcp://localhost:1883");
		assertThat(config.getScheme()).isEqualTo("tcp://");
	}

	@Test
	public void shouldConstructSslUrlWhenTlsEnabled() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic",
			"tls.enabled", "true"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getUrl()).isEqualTo("ssl://localhost:8883");
		assertThat(config.getScheme()).isEqualTo("ssl://");
	}

	@Test
	public void shouldConstructWsUrlWhenWebSocketAndTlsDisabled() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic",
			"transport-type", "websocket"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getUrl()).isEqualTo("ws://localhost:8000");
		assertThat(config.getScheme()).isEqualTo("ws://");
	}

	@Test
	public void shouldConstructWssUrlWhenWebSocketAndTlsEnabled() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic",
			"transport-type", "websocket",
			"tls.enabled", "true"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getUrl()).isEqualTo("wss://localhost:443");
		assertThat(config.getScheme()).isEqualTo("wss://");
	}

	// =========================================================================
	// QoS
	// =========================================================================

	@Test
	public void shouldDefaultToQosOne() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getQos()).isEqualTo(1);
	}

	@Test
	public void shouldAcceptQosZero() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic",
			"qos", "0"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getQos()).isEqualTo(0);
	}

	@Test
	public void shouldAcceptQosTwo() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic",
			"qos", "2"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getQos()).isEqualTo(2);
	}

	@Test
	public void shouldThrowWhenQosIsBelowMinimum() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic",
			"qos", "-1"
		)));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("qos must be 0, 1 or 2");
	}

	@Test
	public void shouldThrowWhenQosIsAboveMaximum() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic",
			"qos", "3"
		)));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("qos must be 0, 1 or 2");
	}

	// =========================================================================
	// Retained
	// =========================================================================

	@Test
	public void shouldDefaultToRetainedFalse() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.isRetained()).isFalse();
	}

	@Test
	public void shouldAcceptRetainedTrue() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic",
			"retained", "true"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.isRetained()).isTrue();
	}

	// =========================================================================
	// Message Headers - Not Supported in MQTT 3
	// =========================================================================

	// =========================================================================
	// Client ID Prefix
	// =========================================================================

	@Test
	public void shouldGenerateClientIdPrefixWhenNotProvided() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getClientIdPrefix()).isNotEmpty();
	}

	@Test
	public void shouldUseProvidedClientIdPrefix() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic",
			"client-id-prefix", "kete-"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getClientIdPrefix()).isEqualTo("kete-");
	}

	// =========================================================================
	// Clean Session
	// =========================================================================

	@Test
	public void shouldDefaultToCleanSessionTrue() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.isCleanSession()).isTrue();
		assertThat(config.getConnectOptions().isCleanSession()).isTrue();
	}

	@Test
	public void shouldAcceptCleanSessionFalse() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic",
			"clean-session", "false"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.isCleanSession()).isFalse();
	}

	// =========================================================================
	// Connection Timeout
	// =========================================================================

	@Test
	public void shouldDefaultToTenSecondsConnectionTimeout() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getConnectionTimeoutSeconds()).isEqualTo(Mqtt3DestinationConfig.DEFAULT_CONNECTION_TIMEOUT_SECONDS);
		assertThat(config.getConnectOptions().getConnectionTimeout()).isEqualTo(Mqtt3DestinationConfig.DEFAULT_CONNECTION_TIMEOUT_SECONDS);
	}

	@Test
	public void shouldAcceptCustomConnectionTimeout() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic",
			"connection-timeout-seconds", "30"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getConnectionTimeoutSeconds()).isEqualTo(30);
	}

	// =========================================================================
	// Keep Alive Interval
	// =========================================================================

	@Test
	public void shouldDefaultToSixtySecondsKeepAlive() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getKeepAliveIntervalSeconds()).isEqualTo(Mqtt3DestinationConfig.DEFAULT_KEEP_ALIVE_INTERVAL_SECONDS);
		assertThat(config.getConnectOptions().getKeepAliveInterval()).isEqualTo(Mqtt3DestinationConfig.DEFAULT_KEEP_ALIVE_INTERVAL_SECONDS);
	}

	@Test
	public void shouldAcceptCustomKeepAliveInterval() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic",
			"keep-alive-interval-seconds", "120"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getKeepAliveIntervalSeconds()).isEqualTo(120);
	}

	// =========================================================================
	// Username and Password
	// =========================================================================

	@Test
	public void shouldDefaultToEmptyUsername() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getUsername()).isEmpty();
	}

	@Test
	public void shouldDefaultToEmptyPassword() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getPassword()).isEmpty();
	}

	@Test
	public void shouldAcceptUsernameAndPassword() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic",
			"username", "mqttuser",
			"password", "mqttpass"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getUsername()).isEqualTo("mqttuser");
		assertThat(config.getPassword()).isEqualTo("mqttpass");
	}

	@Test
	public void shouldSetUsernameOnConnectOptions() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic",
			"username", "mqttuser"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getConnectOptions().getUserName()).isEqualTo("mqttuser");
	}

	@Test
	public void shouldSetPasswordOnConnectOptions() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic",
			"password", "mqttpass"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getConnectOptions().getPassword()).isEqualTo("mqttpass".toCharArray());
	}

	@Test
	public void shouldTrimUsername() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic",
			"username", "  mqttuser  "
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getUsername()).isEqualTo("mqttuser");
	}

	@Test
	public void shouldTrimPassword() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic",
			"password", "  mqttpass  "
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getPassword()).isEqualTo("mqttpass");
	}

	// =========================================================================
	// Connect Options
	// =========================================================================

	@Test
	public void shouldCreateConnectOptions() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getConnectOptions()).isNotNull();
	}

	@Test
	public void shouldEnableAutomaticReconnect() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getConnectOptions().isAutomaticReconnect()).isTrue();
	}

	// =========================================================================
	// tls
	// =========================================================================

	@Test
	public void shouldDefaultToTlsDisabled() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getTls().isEnabled()).isFalse();
	}

	@Test
	public void shouldEnableTls() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "test-topic",
			"tls.enabled", "true"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getTls().isEnabled()).isTrue();
	}

	// =========================================================================
	// Full Configuration
	// =========================================================================

	@Test
	public void shouldInitializeWithFullConfiguration() {

		// arrange

		var configMap = new HashMap<String, Object>();
		configMap.put("kind", "mqtt-3");
		configMap.put("host", "mqtt.example.com");
		configMap.put("port", "8884");
		configMap.put("topic", "keycloak/events");
		configMap.put("transport-type", "tcp");
		configMap.put("qos", "2");
		configMap.put("retained", "true");
		configMap.put("username", "admin");
		configMap.put("password", "secret");
		configMap.put("client-id-prefix", "kete-prod-");
		configMap.put("clean-session", "false");
		configMap.put("connection-timeout-seconds", "15");
		configMap.put("keep-alive-interval-seconds", "45");
		configMap.put("tls.enabled", "true");

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(configMap));

		// act

		config.initialize();

		// assert

		assertThat(config.getHost()).isEqualTo("mqtt.example.com");
		assertThat(config.getPort()).isEqualTo(8884);
		assertThat(config.getTopic()).isEqualTo("keycloak/events");
		assertThat(config.getTransportType()).isEqualTo("tcp");
		assertThat(config.getQos()).isEqualTo(2);
		assertThat(config.isRetained()).isTrue();
		assertThat(config.getUsername()).isEqualTo("admin");
		assertThat(config.getPassword()).isEqualTo("secret");
		assertThat(config.getClientIdPrefix()).isEqualTo("kete-prod-");
		assertThat(config.isCleanSession()).isFalse();
		assertThat(config.getConnectionTimeoutSeconds()).isEqualTo(15);
		assertThat(config.getKeepAliveIntervalSeconds()).isEqualTo(45);
		assertThat(config.getTls().isEnabled()).isTrue();
		assertThat(config.getUrl()).isEqualTo("ssl://mqtt.example.com:8884");
		assertThat(config.getScheme()).isEqualTo("ssl://");
		assertThat(config.getConnectOptions()).isNotNull();
	}

	// =========================================================================
	// Connect Options
	// =========================================================================

	@Test
	public void shouldApplySessionSettingsToConnectOptions() {

		// arrange

		var config = new Mqtt3DestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "mqtt-3",
			"host", "localhost",
			"topic", "events",
			"max-inflight", "50",
			"clean-session", "false",
			"keep-alive-interval-seconds", "15"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getConnectOptions().getMaxInflight()).isEqualTo(50);
		assertThat(config.getConnectOptions().isCleanSession()).isFalse();
		assertThat(config.getConnectOptions().getKeepAliveInterval()).isEqualTo(15);
	}

	@Test
	public void shouldApplyTlsToConnectOptions() {

		for (var verifyHostname : new boolean[] { true, false }) {

			// arrange

			var config = new Mqtt3DestinationConfig();
			config.setConfiguration(new MapConfiguration(Map.of(
				"kind", "mqtt-3",
				"host", "localhost",
				"topic", "events",
				"tls.enabled", "true",
				"tls.verify-hostname", String.valueOf(verifyHostname)
			)));

			// act

			config.initialize();

			// assert

			assertThat(config.getConnectOptions().getSocketFactory()).isInstanceOf(SSLSocketFactory.class);
			assertThat(config.getConnectOptions().isHttpsHostnameVerificationEnabled()).isEqualTo(verifyHostname);
		}
	}
}
