package io.github.fortunen.kete.unittests.utils.mqttutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.HashMap;
import java.util.Map;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.utils.MqttUtils;

public class parseSettingsTests {

	private static MapConfiguration configuration(Map<String, Object> values) {
		return new MapConfiguration(new HashMap<>(values));
	}

	@Test
	public void shouldDefaultToTcpOnPort1883() {

		// act

		var settings = MqttUtils.parseSettings(configuration(Map.of("host", "broker.example", "topic", "events")), TlsMaterial.builder().build());

		// assert

		assertThat(settings.transportType()).isEqualTo("tcp");
		assertThat(settings.url()).isEqualTo("tcp://broker.example:1883");
		assertThat(settings.qos()).isEqualTo(MqttUtils.DEFAULT_QOS);
		assertThat(settings.retained()).isFalse();
		assertThat(settings.cleanSession()).isTrue();
		assertThat(settings.hasCleanSession()).isFalse();
		assertThat(settings.hasKeepAliveInterval()).isFalse();
		assertThat(settings.maxInflight()).isEqualTo(MqttUtils.DEFAULT_MAX_INFLIGHT);
		assertThat(settings.clientIdPrefix()).isNotBlank();
	}

	@Test
	public void shouldUseWebSocketSchemeAndPort() {

		// act

		var settings = MqttUtils.parseSettings(configuration(Map.of("host", "broker.example", "topic", "events", "transport-type", "websocket", "keep-alive-interval-seconds", 15)), TlsMaterial.builder().build());

		// assert

		assertThat(settings.url()).isEqualTo("ws://broker.example:8000");
		assertThat(settings.keepAliveIntervalSeconds()).isEqualTo(15);
		assertThat(settings.hasKeepAliveInterval()).isTrue();
	}

	@Test
	public void shouldRejectQosOutOfRange() {

		// act

		var thrown = catchThrowable(() -> MqttUtils.parseSettings(configuration(Map.of("host", "broker.example", "topic", "events", "qos", 3)), TlsMaterial.builder().build()));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("qos must be 0, 1 or 2");
	}

	@Test
	public void shouldRejectUnknownTransportType() {

		// act

		var thrown = catchThrowable(() -> MqttUtils.parseSettings(configuration(Map.of("host", "broker.example", "topic", "events", "transport-type", "udp")), TlsMaterial.builder().build()));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("transport-type must be 'tcp' or 'websocket'");
	}

	// with none, every event would fail with "too many publishes in progress"

	@Test
	public void shouldRejectMaxInflightBelowOne() {

		for (var maxInflight : new int[] { 0, -1 }) {

			// act

			var thrown = catchThrowable(() -> MqttUtils.parseSettings(configuration(Map.of("host", "broker.example", "topic", "events", "max-inflight", maxInflight)), TlsMaterial.builder().build()));

			// assert

			assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("max-inflight must be positive");
		}
	}

	@Test
	public void shouldRejectNegativeTimes() {

		for (var name : new String[] { "connection-timeout-seconds", "keep-alive-interval-seconds" }) {

			// act

			var thrown = catchThrowable(() -> MqttUtils.parseSettings(configuration(Map.of("host", "broker.example", "topic", "events", name, -1)), TlsMaterial.builder().build()));

			// assert

			assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage(name + " must be non-negative");
		}
	}

	// MQTT has two bytes for the keep-alive interval: 65536 would go out as 0

	@Test
	public void shouldUseTheLongestPossibleTimesForLongerOnes() {

		// act

		var longest = MqttUtils.parseSettings(configuration(Map.of("host", "broker.example", "topic", "events", "connection-timeout-seconds", 2_147_483, "keep-alive-interval-seconds", 65535, "max-inflight", 1)), TlsMaterial.builder().build());
		var tooLong = MqttUtils.parseSettings(configuration(Map.of("host", "broker.example", "topic", "events", "connection-timeout-seconds", 2_147_484, "keep-alive-interval-seconds", 65536, "max-inflight", Integer.MAX_VALUE)), TlsMaterial.builder().build());
		var zero = MqttUtils.parseSettings(configuration(Map.of("host", "broker.example", "topic", "events", "connection-timeout-seconds", 0, "keep-alive-interval-seconds", 0)), TlsMaterial.builder().build());

		// assert

		assertThat(longest.connectionTimeoutSeconds()).isEqualTo(2_147_483);
		assertThat(longest.keepAliveIntervalSeconds()).isEqualTo(65535);
		assertThat(longest.maxInflight()).isEqualTo(1);
		assertThat(tooLong.connectionTimeoutSeconds()).isEqualTo(2_147_483);
		assertThat(tooLong.keepAliveIntervalSeconds()).isEqualTo(65535);
		assertThat(tooLong.maxInflight()).isEqualTo(Integer.MAX_VALUE);
		assertThat(zero.connectionTimeoutSeconds()).isZero();
		assertThat(zero.keepAliveIntervalSeconds()).isZero();
	}
}
