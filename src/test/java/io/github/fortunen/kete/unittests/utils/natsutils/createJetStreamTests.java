package io.github.fortunen.kete.unittests.utils.natsutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import io.github.fortunen.kete.utils.NatsUtils;
import io.nats.client.Connection;
import io.nats.client.JetStream;
import io.nats.client.JetStreamOptions;

public class createJetStreamTests {

	private static JetStreamOptions captureOptions(Connection connection) throws IOException {

		var jetStreamOptions = ArgumentCaptor.forClass(JetStreamOptions.class);

		verify(connection).jetStream(jetStreamOptions.capture());

		return jetStreamOptions.getValue();
	}

	@Test
	public void shouldWaitForAcknowledgementsUpToTheTimeoutAndKeepTheOtherOptionsOfTheLibrary() throws Exception {

		// arrange

		var connection = mock(Connection.class);
		var jetStream = mock(JetStream.class);
		when(connection.jetStream(any())).thenReturn(jetStream);

		// act

		var result = NatsUtils.createJetStream(connection, Duration.ofMillis(7_500));

		// assert

		var library = JetStreamOptions.defaultOptions();
		var options = captureOptions(connection);
		assertThat(result).isSameAs(jetStream);
		assertThat(options.isPublishNoAck()).isFalse();
		assertThat(options.getRequestTimeout()).isEqualTo(Duration.ofMillis(7_500));
		assertThat(options.getPrefix()).isEqualTo(library.getPrefix());
		assertThat(options.isDefaultPrefix()).isTrue();
		assertThat(options.isOptOut290ConsumerCreate()).isEqualTo(library.isOptOut290ConsumerCreate());
	}

	// the client then waits as long as for a connection

	@Test
	public void shouldLeaveTheTimeoutToTheLibraryWhenThereIsNone() throws Exception {

		// arrange

		var connection = mock(Connection.class);

		// act

		NatsUtils.createJetStream(connection, null);

		// assert

		assertThat(captureOptions(connection).getRequestTimeout()).isNull();
	}

	@Test
	public void shouldPassOnWhyThereIsNoJetStream() throws Exception {

		// arrange

		var connection = mock(Connection.class);
		var failure = new IOException("A JetStream context can't be established during close.");
		when(connection.jetStream(any())).thenThrow(failure);

		// act

		var thrown = catchThrowable(() -> NatsUtils.createJetStream(connection, Duration.ofSeconds(7)));

		// assert

		assertThat(thrown).isSameAs(failure);
	}

	@Test
	public void shouldThrowWhenConnectionNull() {

		// act

		var thrown = catchThrowable(() -> NatsUtils.createJetStream(null, Duration.ofSeconds(7)));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("connection is required");
	}
}
