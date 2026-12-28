package io.github.fortunen.kete.unittests.utils.natsutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.NatsUtils;
import io.nats.client.Connection;
import io.nats.client.Connection.Status;

public class isConnectedTests {

	@Test
	public void shouldBeTrueOnlyWhileConnected() {

		for (var status : Status.values()) {

			// arrange

			var connection = mock(Connection.class);
			when(connection.getStatus()).thenReturn(status);

			// act

			var isConnected = NatsUtils.isConnected(connection);

			// assert

			assertThat(isConnected).as(status.name()).isEqualTo(status == Status.CONNECTED);
		}
	}

	@Test
	public void shouldBeFalseWithoutStatus() {

		// act

		var isConnected = NatsUtils.isConnected(mock(Connection.class));

		// assert

		assertThat(isConnected).isFalse();
	}

	@Test
	public void shouldThrowWhenConnectionNull() {

		// act

		var thrown = catchThrowable(() -> NatsUtils.isConnected(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("connection is required");
	}
}
