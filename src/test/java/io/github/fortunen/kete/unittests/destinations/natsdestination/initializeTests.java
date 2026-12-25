package io.github.fortunen.kete.unittests.destinations.natsdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.destinations.nats.NatsDestination;
import io.github.fortunen.kete.destinations.nats.NatsDestinationConfig;
import io.nats.client.Connection;
import io.nats.client.Connection.Status;
import io.nats.client.Nats;
import io.nats.client.Options;

public class initializeTests {

	private Options options;
	private Connection connection;
	private NatsDestination destination;

	@BeforeEach
	void setUp() {

		connection = mock(Connection.class);
		options = new Options.Builder().build();
		destination = new NatsDestination();
		destination.setConfig(mock(NatsDestinationConfig.class));
		when(destination.getConfig().getNatsOptions()).thenReturn(options);
	}

	private Throwable initialize() {

		try (var nats = mockStatic(Nats.class)) {
			nats.when(() -> Nats.connect(options)).thenReturn(connection);
			return catchThrowable(() -> destination.doInitialize());
		}
	}

	@Test
	public void shouldBeHealthyOnceConnected() {

		// arrange

		when(connection.getStatus()).thenReturn(Status.CONNECTED);

		// act

		var thrown = initialize();

		// assert

		assertThat(thrown).isNull();
		assertThat(destination.isHealthy()).isTrue();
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
}
