package io.github.fortunen.kete.unittests.utils.azureservicebusutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mockConstruction;

import java.net.ConnectException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.time.Duration;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.testutils.PortUtils;
import io.github.fortunen.kete.testutils.SilentServer;
import io.github.fortunen.kete.utils.AzureServiceBusUtils;

public class verifyConnectionTests {

	@Test
	public void shouldConnectOnceAndHangUp() throws Exception {

		// arrange

		try (var server = new SilentServer()) {

			// act

			AzureServiceBusUtils.verifyConnection(server.getHost(), server.getPort(), 2000);

			// assert

			await().atMost(Duration.ofSeconds(5)).until(() -> server.getAcceptedConnections() == 1 && server.getOpenConnections() == 0);
		}
	}

	@Test
	public void shouldThrowWhenNothingListens() {

		// arrange

		var port = PortUtils.findFreePort();

		// act

		var thrown = catchThrowable(() -> AzureServiceBusUtils.verifyConnection("127.0.0.1", port, 5000));

		// assert

		assertThat(thrown).isInstanceOf(ConnectException.class);
	}

	@Test
	public void shouldLimitConnectingToTheTimeoutAndCloseTheSocket() throws Exception {

		// arrange

		var failure = new SocketTimeoutException("Connect timed out");

		try (var sockets = mockConstruction(Socket.class, (socket, context) -> doThrow(failure).when(socket).connect(any(), anyInt()))) {

			// act

			var thrown = catchThrowable(() -> AzureServiceBusUtils.verifyConnection("127.0.0.1", 5671, 7000));

			// assert

			assertThat(thrown).isSameAs(failure);
			assertThat(sockets.constructed()).hasSize(1);

			var socket = sockets.constructed().getFirst();
			var order = inOrder(socket);

			order.verify(socket).connect(new InetSocketAddress("127.0.0.1", 5671), 7000);
			order.verify(socket).close();
		}
	}

	@Test
	public void shouldThrowWhenTheHostIsNull() {

		// act

		var thrown = catchThrowable(() -> AzureServiceBusUtils.verifyConnection(null, 5671, 1000));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalArgumentException.class).hasMessageContaining("host");
	}

	@Test
	public void shouldThrowWhenThePortIsOutOfRange() {

		for (var port : new int[] { -1, 65536 }) {

			// act

			var thrown = catchThrowable(() -> AzureServiceBusUtils.verifyConnection("127.0.0.1", port, 1000));

			// assert

			assertThat(thrown).isExactlyInstanceOf(IllegalArgumentException.class).hasMessageContaining(String.valueOf(port));
		}
	}

	@Test
	public void shouldThrowWhenTheTimeoutIsNegative() {

		// act

		var thrown = catchThrowable(() -> AzureServiceBusUtils.verifyConnection("127.0.0.1", 5671, -1));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalArgumentException.class).hasMessageContaining("timeout");
	}
}
