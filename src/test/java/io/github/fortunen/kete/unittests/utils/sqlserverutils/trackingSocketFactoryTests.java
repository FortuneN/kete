package io.github.fortunen.kete.unittests.utils.sqlserverutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.net.InetAddress;
import java.net.Socket;
import java.util.ArrayDeque;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.SqlserverUtils;

public class trackingSocketFactoryTests {

	private final ArrayDeque<Socket> sockets = new ArrayDeque<>();
	private final SqlserverUtils.TrackingSocketFactory factory = new SqlserverUtils.TrackingSocketFactory(sockets);

	@Test
	public void shouldRememberEverySocket() {

		// act

		var first = factory.createSocket();
		var second = factory.createSocket();

		// assert

		assertThat(first.isConnected()).isFalse();
		assertThat(sockets).containsExactly(first, second);
	}

	@Test
	public void shouldRefuseToConnect() {

		// arrange

		var address = InetAddress.getLoopbackAddress();

		// act

		var host = catchThrowable(() -> factory.createSocket("localhost", 1433));
		var hostFrom = catchThrowable(() -> factory.createSocket("localhost", 1433, address, 0));
		var inetAddress = catchThrowable(() -> factory.createSocket(address, 1433));
		var inetAddressFrom = catchThrowable(() -> factory.createSocket(address, 1433, address, 0));

		// assert

		assertThat(host).isInstanceOf(UnsupportedOperationException.class);
		assertThat(hostFrom).isInstanceOf(UnsupportedOperationException.class);
		assertThat(inetAddress).isInstanceOf(UnsupportedOperationException.class);
		assertThat(inetAddressFrom).isInstanceOf(UnsupportedOperationException.class);
		assertThat(sockets).isEmpty();
	}
}
