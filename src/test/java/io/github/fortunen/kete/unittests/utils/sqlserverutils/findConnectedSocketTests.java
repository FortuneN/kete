package io.github.fortunen.kete.unittests.utils.sqlserverutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.NoSuchElementException;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.SqlserverUtils;

public class findConnectedSocketTests {

	@Test
	public void shouldSkipSocketsThatNeverConnectedOrAreClosed() throws Exception {

		// arrange

		try (var server = new ServerSocket(0, 5, InetAddress.getLoopbackAddress());
			var neverConnected = new Socket();
			var closed = new Socket(server.getInetAddress(), server.getLocalPort());
			var connected = new Socket(server.getInetAddress(), server.getLocalPort())) {

			closed.close();

			// act

			var result = SqlserverUtils.findConnectedSocket(List.of(neverConnected, closed, connected));

			// assert

			assertThat(result).isSameAs(connected);
		}
	}

	@Test
	public void shouldThrowWhenNoSocketIsConnected() throws Exception {

		// arrange

		try (var neverConnected = new Socket()) {

			// act

			var thrown = catchThrowable(() -> SqlserverUtils.findConnectedSocket(List.of(neverConnected)));

			// assert

			assertThat(thrown).isInstanceOf(NoSuchElementException.class);
		}
	}

	@Test
	public void shouldThrowWhenSocketsNull() {

		// act

		var thrown = catchThrowable(() -> SqlserverUtils.findConnectedSocket(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("sockets is required");
	}
}
