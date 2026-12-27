package io.github.fortunen.kete.unittests.utils.httpendpointutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.HttpEndpointUtils;

public class filterCustomHeadersTests {

	@Test
	public void shouldDropEachHeaderThatTheDestinationSetsItself() {

		for (var name : new String[] { "Content-Type", "content-type", "CONTENT-TYPE", "x-eventkind", "X-EventKind", "X-EVENTKIND", "x-eventtype", "X-EventType", "X-EVENTTYPE" }) {

			// arrange

			var customHeaders = Set.of(Map.entry(name, "mine"), Map.entry("X-Custom", "keep"));

			// act

			var filtered = HttpEndpointUtils.filterCustomHeaders(customHeaders);

			// assert

			assertThat(filtered).as(name).containsExactly(Map.entry("X-Custom", "keep"));
		}
	}

	@Test
	public void shouldKeepHeadersWithSimilarNames() {

		// arrange

		var customHeaders = Set.of(Map.entry("Content-Type-2", "1"), Map.entry("eventkind", "2"), Map.entry("eventtype", "3"), Map.entry("x-eventtypes", "4"), Map.entry("Content-Encoding", "5"), Map.entry("Authorization", "6"));

		// act

		var filtered = HttpEndpointUtils.filterCustomHeaders(customHeaders);

		// assert

		assertThat(filtered).isEqualTo(customHeaders);
	}

	@Test
	public void shouldNotChangeTheGivenHeaders() {

		// arrange

		var customHeaders = new LinkedHashSet<>(List.of(Map.entry("Content-Type", "text/plain"), Map.entry("X-Custom", "keep")));

		// act

		HttpEndpointUtils.filterCustomHeaders(customHeaders);

		// assert

		assertThat(customHeaders).containsExactly(Map.entry("Content-Type", "text/plain"), Map.entry("X-Custom", "keep"));
	}

	@Test
	public void shouldReturnNothingWithoutCustomHeaders() {

		// act

		var filtered = HttpEndpointUtils.filterCustomHeaders(Set.of());

		// assert

		assertThat(filtered).isEmpty();
	}

	@Test
	public void shouldThrowWhenCustomHeadersNull() {

		// act

		var thrown = catchThrowable(() -> HttpEndpointUtils.filterCustomHeaders(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("customHeaders is required");
	}
}
