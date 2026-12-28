package io.github.fortunen.kete.unittests.utils.signalrutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

import com.microsoft.signalr.HubConnection;
import com.microsoft.signalr.HubConnectionState;

import io.github.fortunen.kete.utils.SignalRUtils;

public class isConnectedTests {

	@Test
	public void shouldBeTrueOnlyInTheConnectedState() {

		for (var state : HubConnectionState.values()) {

			// arrange

			var hubConnection = mock(HubConnection.class);
			when(hubConnection.getConnectionState()).thenReturn(state);

			// act

			var connected = SignalRUtils.isConnected(hubConnection);

			// assert

			assertThat(connected).as(state.toString()).isEqualTo(state == HubConnectionState.CONNECTED);
		}
	}

	@Test
	public void shouldThrowWhenHubConnectionNull() {

		// act

		var thrown = catchThrowable(() -> SignalRUtils.isConnected(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("hubConnection is required");
	}
}
