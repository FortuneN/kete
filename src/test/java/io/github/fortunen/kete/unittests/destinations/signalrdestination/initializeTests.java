package io.github.fortunen.kete.unittests.destinations.signalrdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.microsoft.signalr.HttpHubConnectionBuilder;
import com.microsoft.signalr.HubConnection;
import com.microsoft.signalr.HubConnectionState;

import io.github.fortunen.kete.destinations.signalr.SignalRDestination;
import io.github.fortunen.kete.destinations.signalr.SignalRDestinationConfig;
import io.reactivex.rxjava3.core.Completable;

public class initializeTests {

	private HubConnection hubConnection;
	private SignalRDestination destination;

	@BeforeEach
	void setUp() {

		hubConnection = mock(HubConnection.class);

		var config = mock(SignalRDestinationConfig.class);
		var hubConnectionBuilder = mock(HttpHubConnectionBuilder.class);

		when(hubConnectionBuilder.build()).thenReturn(hubConnection);
		when(config.getHubConnectionBuilder()).thenReturn(hubConnectionBuilder);

		destination = new SignalRDestination();
		destination.setConfig(config);
	}

	@Test
	public void shouldBeHealthyOnceConnected() {

		// arrange

		when(hubConnection.start()).thenReturn(Completable.complete());
		when(hubConnection.getConnectionState()).thenReturn(HubConnectionState.CONNECTED);

		// act

		destination.doInitialize();

		// assert

		assertThat(destination.isHealthy()).isTrue();
	}

	@Test
	public void shouldFailWhenTheHubDoesNotAnswerInTime() {

		// arrange

		when(hubConnection.start()).thenReturn(Completable.never());

		// act

		var thrown = catchThrowable(() -> destination.doInitialize());

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("failed to connect to SignalR hub within 0 seconds");
	}
}
