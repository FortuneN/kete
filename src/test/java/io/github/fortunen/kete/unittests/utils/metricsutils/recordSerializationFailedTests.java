package io.github.fortunen.kete.unittests.utils.metricsutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.utils.MetricsUtils;
import io.micrometer.core.instrument.Metrics;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

public class recordSerializationFailedTests {

	private SimpleMeterRegistry meterRegistry;

	@BeforeEach
	void setUp() {
		Metrics.globalRegistry.forEachMeter(Metrics.globalRegistry::remove);
		meterRegistry = new SimpleMeterRegistry();
		Metrics.globalRegistry.add(meterRegistry);
		MetricsUtils.configure(true);
	}

	@AfterEach
	void tearDown() {
		Metrics.globalRegistry.remove(meterRegistry);
		meterRegistry.close();
		MetricsUtils.configure(false);
	}

	@Test
	public void shouldCountEveryFailure() {

		// act

		MetricsUtils.recordSerializationFailed("xml", "LOGIN", "master", "IOException");
		MetricsUtils.recordSerializationFailed("xml", "LOGIN", "master", "IOException");

		// assert

		var counter = meterRegistry.find(Constants.ID + ".events.serialization.failed.total")
			.tag("serializer", "xml")
			.tag("event_type", "LOGIN")
			.tag("realm", "master")
			.tag("error_type", "IOException")
			.counter();

		assertThat(counter).isNotNull();
		assertThat(counter.count()).isEqualTo(2.0);
	}

	@Test
	public void shouldNotRecordWhenDisabled() {

		// arrange

		MetricsUtils.configure(false);

		// act

		MetricsUtils.recordSerializationFailed("xml", "LOGIN", "master", "IOException");

		// assert

		assertThat(meterRegistry.find(Constants.ID + ".events.serialization.failed.total").counter()).isNull();
	}

	@Test
	public void shouldThrowForNullSerializer() {

		// act

		var thrown = catchThrowable(() -> MetricsUtils.recordSerializationFailed(null, "LOGIN", "master", "IOException"));

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("serializer is required");
	}
}
