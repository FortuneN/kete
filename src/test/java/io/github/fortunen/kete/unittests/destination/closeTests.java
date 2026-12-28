package io.github.fortunen.kete.unittests.destination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import org.junit.jupiter.api.Test;

class closeTests {

	@Test
	void shouldCloseDestination() {

		// arrange

		var destination = new TestDestination();

		// act

		destination.close();

		// assert

		assertThat(destination.getCloseCount()).isEqualTo(1);
	}

	@Test
	void shouldCloseDestinationWithoutConfig() {

		// arrange

		var destination = new TestDestination();
		destination.setConfig(null);

		// act

		var thrown = catchThrowable(destination::close);

		// assert

		assertThat(thrown).isNull();
		assertThat(destination.getCloseCount()).isEqualTo(1);
	}
}
