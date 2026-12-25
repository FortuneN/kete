package io.github.fortunen.kete.unittests.utils.avroutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.AvroUtils;

public class findSchemaTests {

	@Test
	public void shouldReturnTheSchemaOfEachEventKind() {

		// act

		var event = AvroUtils.findSchema("Event");
		var adminEvent = AvroUtils.findSchema("AdminEvent");

		// assert

		assertThat(event.getName()).isEqualTo("Event");
		assertThat(adminEvent.getName()).isEqualTo("AdminEvent");
	}

	@Test
	public void shouldThrowWhenSchemaIsUnknown() {

		// act

		var thrown = catchThrowable(() -> AvroUtils.findSchema("Unknown"));

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("Schema not found: Unknown");
	}
}
