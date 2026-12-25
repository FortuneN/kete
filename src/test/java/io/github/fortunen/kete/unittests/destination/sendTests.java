package io.github.fortunen.kete.unittests.destination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.EventMessage;

class sendTests {

	@Test
	void shouldHandMessageToDestination() {

		// arrange

		var destination = new TestDestination();
		var message = mock(EventMessage.class);

		// act

		destination.send(message);

		// assert

		assertThat(destination.getSentMessages()).containsExactly(message);
	}

	@Test
	void shouldThrowWhenMessageIsNull() {

		// arrange

		var destination = new TestDestination();

		// act

		var thrown = catchThrowable(() -> destination.send(null));

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("message is required");
		assertThat(destination.getSentMessages()).isEmpty();
	}
}
