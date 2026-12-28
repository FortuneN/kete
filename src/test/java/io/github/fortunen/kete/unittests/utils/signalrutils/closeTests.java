package io.github.fortunen.kete.unittests.utils.signalrutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.java_websocket.drafts.Draft_6455;
import org.junit.jupiter.api.Test;

import com.microsoft.signalr.HubConnection;
import com.microsoft.signalr.TransportEnum;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.testutils.RecordingWebSocketServer;
import io.github.fortunen.kete.utils.SignalRUtils;
import io.reactivex.rxjava3.core.Completable;

public class closeTests {

	@Test
	public void shouldEndTheConnection() throws Exception {

		// arrange

		try (var hub = new RecordingWebSocketServer(message -> message.contains("\"protocol\"") ? "{}\u001E" : null, null, new Draft_6455())) {

			var hubConnection = SignalRUtils.createConnectionBuilder("http://127.0.0.1:" + hub.getPort(), Map.of(), null, null, 5, TlsMaterial.builder().build())
				.withTransport(TransportEnum.WEBSOCKETS)
				.shouldSkipNegotiate(true)
				.build();

			SignalRUtils.connect(hubConnection, 5);
			assertThat(SignalRUtils.isConnected(hubConnection)).isTrue();

			// act

			SignalRUtils.close(hubConnection, 5);

			// assert

			assertThat(SignalRUtils.isConnected(hubConnection)).isFalse();
			assertThat(hub.takeCloseCode()).isEqualTo(1000);
		}
	}

	@Test
	public void shouldWaitUntilTheHubHasStopped() {

		// arrange

		var stop = mock(Completable.class);
		var hubConnection = mock(HubConnection.class);
		when(hubConnection.stop()).thenReturn(stop);

		// act

		SignalRUtils.close(hubConnection, 7);

		// assert

		verify(stop).blockingAwait(7, TimeUnit.SECONDS);
	}

	@Test
	public void shouldGiveUpWhenTheHubDoesNotStopInTime() {

		// arrange

		var hubConnection = mock(HubConnection.class);
		when(hubConnection.stop()).thenReturn(Completable.never());

		// act & assert

		assertThatCode(() -> SignalRUtils.close(hubConnection, 0)).doesNotThrowAnyException();
	}

	@Test
	public void shouldIgnoreAFailureToStop() {

		// arrange

		var failing = mock(HubConnection.class);
		var throwing = mock(HubConnection.class);
		when(failing.stop()).thenReturn(Completable.error(new IllegalStateException("the hub is gone")));
		when(throwing.stop()).thenThrow(new IllegalStateException("the hub is gone"));

		// act

		var thrownByFailing = catchThrowable(() -> SignalRUtils.close(failing, 5));
		var thrownByThrowing = catchThrowable(() -> SignalRUtils.close(throwing, 5));

		// assert

		assertThat(thrownByFailing).isNull();
		assertThat(thrownByThrowing).isNull();
		verify(failing).stop();
		verify(throwing).stop();
	}

	@Test
	public void shouldDoNothingWithoutHubConnection() {

		// act & assert

		assertThatCode(() -> SignalRUtils.close(null, 5)).doesNotThrowAnyException();
	}
}
