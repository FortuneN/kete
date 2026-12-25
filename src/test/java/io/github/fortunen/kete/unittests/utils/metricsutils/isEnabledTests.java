package io.github.fortunen.kete.unittests.utils.metricsutils;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.MetricsUtils;

public class isEnabledTests {

	@AfterEach
	void tearDown() {
		MetricsUtils.configure(false);
	}

	@Test
	public void shouldFollowTheLastConfiguredValue() {

		// act

		MetricsUtils.configure(true);
		var afterTurningOn = MetricsUtils.isEnabled();

		MetricsUtils.configure(false);
		var afterTurningOff = MetricsUtils.isEnabled();

		// assert

		assertThat(afterTurningOn).isTrue();
		assertThat(afterTurningOff).isFalse();
	}
}
