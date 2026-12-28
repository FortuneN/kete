package io.github.fortunen.kete.unittests.utils.signalrutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import com.microsoft.signalr.HubConnection;

import io.github.fortunen.kete.utils.SignalRUtils;
import io.reactivex.rxjava3.core.Completable;

public class connectTests {

	@Test
	public void shouldWaitUntilTheHubIsConnected() {

		// arrange

		var start = mock(Completable.class);
		var hubConnection = mock(HubConnection.class);
		when(hubConnection.start()).thenReturn(start);
		when(start.blockingAwait(7, TimeUnit.SECONDS)).thenReturn(true);

		// act

		SignalRUtils.connect(hubConnection, 7);

		// assert

		verify(hubConnection).start();
		verify(start).blockingAwait(7, TimeUnit.SECONDS);
	}

	@Test
	public void shouldFailWhenTheHubDoesNotAnswerInTime() {

		// arrange

		var hubConnection = mock(HubConnection.class);
		when(hubConnection.start()).thenReturn(Completable.never());

		// act

		var thrown = catchThrowable(() -> SignalRUtils.connect(hubConnection, 0));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("failed to connect to SignalR hub within 0 seconds");
	}

	@Test
	public void shouldPassOnWhyTheHubCannotBeReached() {

		// arrange

		var hubConnection = mock(HubConnection.class);
		var failure = new IllegalArgumentException("Unexpected status code returned from negotiate: 401 Unauthorized.");
		when(hubConnection.start()).thenReturn(Completable.error(failure));

		// act

		var thrown = catchThrowable(() -> SignalRUtils.connect(hubConnection, 5));

		// assert

		assertThat(thrown).isSameAs(failure);
	}

	@Test
	public void shouldThrowWhenHubConnectionNull() {

		// act

		var thrown = catchThrowable(() -> SignalRUtils.connect(null, 5));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("hubConnection is required");
	}
}
