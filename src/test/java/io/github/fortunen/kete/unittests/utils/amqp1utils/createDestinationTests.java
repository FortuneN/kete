package io.github.fortunen.kete.unittests.utils.amqp1utils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.Amqp1Utils;
import jakarta.jms.InvalidDestinationException;
import jakarta.jms.Queue;
import jakarta.jms.Session;
import jakarta.jms.Topic;

public class createDestinationTests {

	@Test
	public void shouldCreateAQueueOrATopic() throws Exception {

		// arrange

		var queue = mock(Queue.class);
		var topic = mock(Topic.class);
		var session = mock(Session.class);
		when(session.createQueue("events")).thenReturn(queue);
		when(session.createTopic("events")).thenReturn(topic);

		// act & assert

		assertThat(Amqp1Utils.createDestination(session, "events", true)).isSameAs(queue);
		assertThat(Amqp1Utils.createDestination(session, "events", false)).isSameAs(topic);
	}

	@Test
	public void shouldPassOnTheExceptionOfTheClient() throws Exception {

		// arrange

		var session = mock(Session.class);
		var refusal = new InvalidDestinationException("not a queue");
		when(session.createQueue("events")).thenThrow(refusal);

		// act

		var thrown = catchThrowable(() -> Amqp1Utils.createDestination(session, "events", true));

		// assert

		assertThat(thrown).isSameAs(refusal);
	}

	@Test
	public void shouldThrowWhenSessionNull() {

		// act

		var thrown = catchThrowable(() -> Amqp1Utils.createDestination(null, "events", true));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("session is required");
	}
}
