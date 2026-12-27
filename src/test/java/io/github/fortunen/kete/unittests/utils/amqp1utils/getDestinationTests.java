package io.github.fortunen.kete.unittests.utils.amqp1utils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.concurrent.ConcurrentHashMap;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.testutils.ThreadUtils;
import io.github.fortunen.kete.utils.Amqp1Utils;
import jakarta.jms.Destination;
import jakarta.jms.JMSException;
import jakarta.jms.Queue;
import jakarta.jms.Session;
import jakarta.jms.Topic;

public class getDestinationTests {

	@Test
	public void shouldCreateEachDestinationOnce() throws Exception {

		// arrange

		var logins = mock(Queue.class);
		var logouts = mock(Queue.class);
		var session = mock(Session.class);
		var cache = new ConcurrentHashMap<String, Destination>();
		when(session.createQueue("login")).thenReturn(logins);
		when(session.createQueue("logout")).thenReturn(logouts);

		// act

		var first = Amqp1Utils.getDestination(cache, session, "login", true);
		var second = Amqp1Utils.getDestination(cache, session, "logout", true);
		var third = Amqp1Utils.getDestination(cache, session, "login", true);

		// assert

		assertThat(first).isSameAs(logins);
		assertThat(second).isSameAs(logouts);
		assertThat(third).isSameAs(logins);
		verify(session).createQueue("login");
		verify(session).createQueue("logout");
		verify(session, never()).createTopic(anyString());
	}

	@Test
	public void shouldCreateATopic() throws Exception {

		// arrange

		var topic = mock(Topic.class);
		var session = mock(Session.class);
		when(session.createTopic("login")).thenReturn(topic);

		// act

		var destination = Amqp1Utils.getDestination(new ConcurrentHashMap<>(), session, "login", false);

		// assert

		assertThat(destination).isSameAs(topic);
	}

	@Test
	public void shouldCreateADestinationOnceForManyThreads() throws Exception {

		// arrange

		var queue = mock(Queue.class);
		var session = mock(Session.class);
		var cache = new ConcurrentHashMap<String, Destination>();
		when(session.createQueue("login")).thenReturn(queue);

		// act

		var wrongAnswers = ThreadUtils.countWrongAnswers(repetition -> Amqp1Utils.getDestination(cache, session, "login", true) == queue);

		// assert

		assertThat(wrongAnswers).isZero();
		verify(session).createQueue("login");
	}

	@Test
	public void shouldTryAgainAfterAFailure() throws Exception {

		// arrange

		var queue = mock(Queue.class);
		var session = mock(Session.class);
		var failure = new JMSException("The Session is closed");
		var cache = new ConcurrentHashMap<String, Destination>();
		when(session.createQueue("login")).thenThrow(failure).thenReturn(queue);

		// act

		var thrown = catchThrowable(() -> Amqp1Utils.getDestination(cache, session, "login", true));
		var destination = Amqp1Utils.getDestination(cache, session, "login", true);

		// assert

		assertThat(thrown).isExactlyInstanceOf(RuntimeException.class).hasCause(failure);
		assertThat(destination).isSameAs(queue);
	}

	@Test
	public void shouldThrowWhenCacheNull() {

		// act

		var thrown = catchThrowable(() -> Amqp1Utils.getDestination(null, mock(Session.class), "login", true));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("cache is required");
	}

	@Test
	public void shouldThrowWhenSessionNull() {

		// arrange - also for a destination that has been created before

		var cache = new ConcurrentHashMap<String, Destination>();
		cache.put("login", mock(Queue.class));

		// act

		var thrown = catchThrowable(() -> Amqp1Utils.getDestination(cache, null, "login", true));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("session is required");
	}
}
