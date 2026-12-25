package io.github.fortunen.kete.unittests.utils.mqttutils;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.MqttUtils;

public class connectTimeToWaitMillisTests {

	@Test
	public void shouldAllowConfiguredTimeForEveryStep() {

		// act

		var result = MqttUtils.connectTimeToWaitMillis(10);

		// assert

		assertThat(result).isEqualTo(30_000);
	}

	@Test
	public void shouldKeepZeroAsNoLimit() {

		// act

		var result = MqttUtils.connectTimeToWaitMillis(0);

		// assert

		assertThat(result).isZero();
	}

	@Test
	public void shouldNotOverflow() {

		// act

		var result = MqttUtils.connectTimeToWaitMillis(Integer.MAX_VALUE);

		// assert

		assertThat(result).isEqualTo(Integer.MAX_VALUE * 3000L);
	}
}
