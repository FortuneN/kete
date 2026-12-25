package io.github.fortunen.kete.unittests.destinations.natsjetstreamdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import io.github.fortunen.kete.destinations.natsjetstream.NatsJetStreamDestination;
import io.github.fortunen.kete.destinations.natsjetstream.NatsJetStreamDestinationConfig;
import io.nats.client.Connection;
import io.nats.client.Connection.Status;
import io.nats.client.JetStream;
import io.nats.client.JetStreamManagement;
import io.nats.client.JetStreamOptions;
import io.nats.client.Nats;
import io.nats.client.Options;
import io.nats.client.api.StreamInfo;

public class initializeTests {

	private Options options;
	private Connection connection;
	private JetStreamManagement management;
	private NatsJetStreamDestination destination;

	@BeforeEach
	void setUp() throws Exception {

		connection = mock(Connection.class);
		options = new Options.Builder().build();
		management = mock(JetStreamManagement.class);

		var config = mock(NatsJetStreamDestinationConfig.class);

		when(config.getStream()).thenReturn("EVENTS");
		when(config.getNatsOptions()).thenReturn(options);
		when(connection.jetStreamManagement()).thenReturn(management);
		when(config.getPublishTimeout()).thenReturn(Duration.ofSeconds(7));

		destination = new NatsJetStreamDestination();
		destination.setConfig(config);
	}

	private Throwable initialize() {

		try (var nats = mockStatic(Nats.class)) {
			nats.when(() -> Nats.connect(options)).thenReturn(connection);
			return catchThrowable(() -> destination.doInitialize());
		}
	}

	@Test
	public void shouldWaitForAcknowledgementsUpToThePublishTimeout() throws Exception {

		// arrange

		var streamInfo = mock(StreamInfo.class);
		when(connection.getStatus()).thenReturn(Status.CONNECTED);
		when(management.getStreamInfo("EVENTS")).thenReturn(streamInfo);
		when(connection.jetStream(any())).thenReturn(mock(JetStream.class));

		// act

		var thrown = initialize();

		// assert

		var jetStreamOptions = ArgumentCaptor.forClass(JetStreamOptions.class);
		verify(connection).jetStream(jetStreamOptions.capture());
		assertThat(thrown).isNull();
		assertThat(destination.isHealthy()).isTrue();
		assertThat(jetStreamOptions.getValue().isPublishNoAck()).isFalse();
		assertThat(jetStreamOptions.getValue().getRequestTimeout()).isEqualTo(Duration.ofSeconds(7));
	}

	@Test
	public void shouldFailWhenTheConnectionIsNotUp() {

		// arrange

		when(connection.getStatus()).thenReturn(Status.DISCONNECTED);

		// act

		var thrown = initialize();

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("failed to connect to NATS server");
	}

	@Test
	public void shouldFailWhenTheStreamDoesNotExist() {

		// arrange

		when(connection.getStatus()).thenReturn(Status.CONNECTED);

		// act

		var thrown = initialize();

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("stream 'EVENTS' does not exist on the NATS server");
	}
}
