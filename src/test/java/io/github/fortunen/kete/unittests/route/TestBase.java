package io.github.fortunen.kete.unittests.route;

import io.github.fortunen.kete.Matcher;
import io.github.fortunen.kete.Route;
import io.github.fortunen.kete.utils.MetricsUtils;
import io.micrometer.core.instrument.Metrics;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;

public class TestBase {

	protected Route route;
	protected SimpleMeterRegistry meterRegistry;

	@AfterEach
	void cleanup() throws Exception {

		if (route != null) {
			route.close();
			route = null;
		}

		if (meterRegistry != null) {
			MetricsUtils.configure(false);
			Metrics.globalRegistry.remove(meterRegistry);
			meterRegistry.close();
			meterRegistry = null;
		}
	}

	protected void enableMetrics() {

		Metrics.globalRegistry.forEachMeter(Metrics.globalRegistry::remove);
		meterRegistry = new SimpleMeterRegistry();
		Metrics.globalRegistry.add(meterRegistry);
		MetricsUtils.configure(true);
	}

	protected Matcher createAndInitializeMatcher(Matcher matcher, String pattern) {

		matcher.setPattern(pattern);
		matcher.initialize();
		return matcher;
	}
}
