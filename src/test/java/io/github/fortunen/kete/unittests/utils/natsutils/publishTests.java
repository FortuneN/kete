package io.github.fortunen.kete.unittests.utils.natsutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import io.github.fortunen.kete.testutils.FakeNats;
import io.github.fortunen.kete.utils.NatsUtils;
import io.nats.client.JetStream;
import io.nats.client.JetStreamApiException;
import io.nats.client.Message;
import io.nats.client.Nats;
import io.nats.client.impl.Headers;

public class publishTests {

	private static final String SUBJECT = "events.LOGIN";
	private static final byte[] BODY = { 0, 1, '\r', '\n', (byte) 0xFF };

	@Test
	public void shouldDeliverTheMessageToTheStream() throws Exception {

		// arrange

		try (var nats = new FakeNats(subject -> "{\"stream\":\"EVENTS\",\"seq\":1}"); var connection = Nats.connect(nats.getUrl())) {

			var jetStream = NatsUtils.createJetStream(connection, Duration.ofSeconds(5));

			// act

			NatsUtils.publish(jetStream, SUBJECT, new Headers().put("eventtype", "LOGIN"), BODY);

			// assert

			assertThat(nats.getMessages()).hasSize(1);
			assertThat(nats.getMessages().getFirst().subject()).isEqualTo(SUBJECT);
			assertThat(nats.getMessages().getFirst().headers()).isEqualTo("NATS/1.0\r\neventtype:LOGIN\r\n\r\n");
			assertThat(nats.getMessages().getFirst().body()).containsExactly(BODY);
		}
	}

	@Test
	public void shouldFailWhenTheStreamRefusesTheMessage() throws Exception {

		// arrange

		try (var nats = new FakeNats(subject -> "{\"error\":{\"code\":503,\"err_code\":10077,\"description\":\"maximum messages exceeded\"}}"); var connection = Nats.connect(nats.getUrl())) {

			var jetStream = NatsUtils.createJetStream(connection, Duration.ofSeconds(5));

			// act

			var thrown = catchThrowable(() -> NatsUtils.publish(jetStream, SUBJECT, new Headers(), BODY));

			// assert

			assertThat(thrown).asInstanceOf(InstanceOfAssertFactories.type(JetStreamApiException.class)).extracting(JetStreamApiException::getApiErrorCode).isEqualTo(10077);
		}
	}

	@Test
	public void shouldFailWhenTheAcknowledgementDoesNotComeInTime() throws Exception {

		// arrange

		try (var nats = new FakeNats(subject -> null); var connection = Nats.connect(nats.getUrl())) {

			var jetStream = NatsUtils.createJetStream(connection, Duration.ofMillis(300));
			var start = System.nanoTime();

			// act

			var thrown = catchThrowable(() -> NatsUtils.publish(jetStream, SUBJECT, new Headers(), BODY));

			// assert

			assertThat(thrown).isInstanceOf(IOException.class);
			assertThat(Duration.ofNanos(System.nanoTime() - start)).isBetween(Duration.ofMillis(290), Duration.ofSeconds(5));
			assertThat(nats.getMessages()).hasSize(1);
		}
	}

	@Test
	public void shouldNeedNeitherHeadersNorBody() throws Exception {

		// arrange

		var jetStream = mock(JetStream.class);

		// act

		NatsUtils.publish(jetStream, "events-é", null, null);

		// assert

		var message = ArgumentCaptor.forClass(Message.class);
		verify(jetStream).publish(message.capture());
		assertThat(message.getValue().getSubject()).isEqualTo("events-é");
		assertThat(message.getValue().hasHeaders()).isFalse();
		assertThat(message.getValue().getData()).isEqualTo("".getBytes(StandardCharsets.UTF_8));
		assertThat(message.getValue().getReplyTo()).isNull();
	}

	@Test
	public void shouldPassOnWhyTheMessageCannotBeSent() throws Exception {

		// arrange

		var jetStream = mock(JetStream.class);
		var failure = new IllegalStateException("Connection is Closed");
		when(jetStream.publish(any(Message.class))).thenThrow(failure);

		// act

		var thrown = catchThrowable(() -> NatsUtils.publish(jetStream, SUBJECT, new Headers(), BODY));

		// assert

		assertThat(thrown).isSameAs(failure);
	}

	@Test
	public void shouldThrowWhenJetStreamNull() {

		// act

		var thrown = catchThrowable(() -> NatsUtils.publish(null, SUBJECT, new Headers(), BODY));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("jetStream is required");
	}
}
