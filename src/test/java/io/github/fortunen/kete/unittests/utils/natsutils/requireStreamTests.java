package io.github.fortunen.kete.unittests.utils.natsutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.util.List;

import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.testutils.FakeNats;
import io.github.fortunen.kete.utils.NatsUtils;
import io.nats.client.Connection;
import io.nats.client.JetStreamApiException;
import io.nats.client.JetStreamManagement;
import io.nats.client.Nats;

public class requireStreamTests {

	private static final String FOUND = "{\"type\":\"io.nats.jetstream.api.v1.stream_info_response\",\"config\":{\"name\":\"EVENTS\",\"subjects\":[\"events.>\"]},\"created\":\"2026-01-01T00:00:00Z\",\"state\":{\"messages\":0}}";
	private static final String NOT_FOUND = "{\"type\":\"io.nats.jetstream.api.v1.stream_info_response\",\"error\":{\"code\":404,\"err_code\":10059,\"description\":\"stream not found\"}}";
	private static final String NOT_ALLOWED = "{\"type\":\"io.nats.jetstream.api.v1.stream_info_response\",\"error\":{\"code\":503,\"err_code\":10039,\"description\":\"JetStream not enabled for account\"}}";

	@Test
	public void shouldAcceptAStreamThatTheServerKnows() throws Exception {

		// arrange

		try (var nats = new FakeNats(subject -> FOUND); var connection = Nats.connect(nats.getUrl())) {

			// act

			var thrown = catchThrowable(() -> NatsUtils.requireStream(connection, "EVENTS"));

			// assert

			assertThat(thrown).isNull();
			assertThat(nats.getMessages()).extracting(FakeNats.Message::subject).isEqualTo(List.of("$JS.API.STREAM.INFO.EVENTS"));
		}
	}

	@Test
	public void shouldNameTheStreamThatTheServerDoesNotKnow() throws Exception {

		// arrange

		try (var nats = new FakeNats(subject -> NOT_FOUND); var connection = Nats.connect(nats.getUrl())) {

			// act

			var thrown = catchThrowable(() -> NatsUtils.requireStream(connection, "EVENTS"));

			// assert

			assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("stream 'EVENTS' does not exist on the NATS server");
			assertThat(thrown.getCause()).asInstanceOf(InstanceOfAssertFactories.type(JetStreamApiException.class)).extracting(JetStreamApiException::getApiErrorCode).isEqualTo(10059);
		}
	}

	@Test
	public void shouldNameTheStreamWhenTheClientReturnsNothing() throws Exception {

		// arrange

		var connection = mock(Connection.class);
		when(connection.jetStreamManagement()).thenReturn(mock(JetStreamManagement.class));

		// act

		var thrown = catchThrowable(() -> NatsUtils.requireStream(connection, "EVENTS"));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("stream 'EVENTS' does not exist on the NATS server");
	}

	@Test
	public void shouldPassOnWhyTheServerCannotBeAsked() throws Exception {

		// arrange

		var connection = mock(Connection.class);
		var failure = new IOException("A JetStream context can't be established during close.");
		when(connection.jetStreamManagement()).thenThrow(failure);

		// act

		var thrown = catchThrowable(() -> NatsUtils.requireStream(connection, "EVENTS"));

		// assert

		assertThat(thrown).isSameAs(failure);
	}

	@Test
	public void shouldThrowWhenConnectionNull() {

		// act

		var thrown = catchThrowable(() -> NatsUtils.requireStream(null, "EVENTS"));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("connection is required");
	}

	@Test
	public void shouldPassOnEveryOtherAnswerOfTheServer() throws Exception {

		// arrange

		try (var nats = new FakeNats(subject -> NOT_ALLOWED); var connection = Nats.connect(nats.getUrl())) {

			// act

			var thrown = catchThrowable(() -> NatsUtils.requireStream(connection, "EVENTS"));

			// assert

			assertThat(thrown).asInstanceOf(InstanceOfAssertFactories.type(JetStreamApiException.class)).extracting(JetStreamApiException::getApiErrorCode).isEqualTo(10039);
		}
	}
}
