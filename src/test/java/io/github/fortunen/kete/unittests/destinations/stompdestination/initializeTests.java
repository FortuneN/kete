package io.github.fortunen.kete.unittests.destinations.stompdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import javax.net.SocketFactory;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.destinations.stomp.StompDestination;
import io.github.fortunen.kete.destinations.stomp.StompDestinationConfig;

public class initializeTests {

	private static final String CONNECTED = "CONNECTED\nversion:1.2\n\n\0";

	private TlsMaterial tls;
	private SocketFactory socketFactory;
	private StompDestination destination;
	private StompDestinationConfig config;
	private ByteArrayOutputStream sentFrames;

	@BeforeEach
	void setUp() {

		tls = mock(TlsMaterial.class);
		sentFrames = new ByteArrayOutputStream();
		socketFactory = mock(SocketFactory.class);
		config = mock(StompDestinationConfig.class);

		when(config.getTls()).thenReturn(tls);
		when(config.getPort()).thenReturn(61613);
		when(config.getHost()).thenReturn("broker");
		when(config.getReadTimeoutSeconds()).thenReturn(30);
		when(config.getHeartBeatOutgoingSeconds()).thenReturn(10);
		when(config.getSocketFactory()).thenReturn(socketFactory);
		when(config.getConnectHeaders()).thenReturn(new HashMap<>(Map.of("login", "alice")));

		destination = new StompDestination();
		destination.setConfig(config);
	}

	private <T extends Socket> T useSocket(Class<T> type, String answer) throws IOException {

		var socket = mock(type);

		when(socket.getOutputStream()).thenReturn(sentFrames);
		when(socketFactory.createSocket("broker", 61613)).thenReturn(socket);
		when(socket.getInputStream()).thenReturn(new ByteArrayInputStream(answer.getBytes(StandardCharsets.UTF_8)));

		return socket;
	}

	@Test
	public void shouldConnectToTheBroker() throws Exception {

		// arrange

		var socket = useSocket(Socket.class, CONNECTED);

		// act

		destination.doInitialize();

		// assert

		verify(socket).setSoTimeout(30_000);
		assertThat(sentFrames.toString(StandardCharsets.UTF_8)).startsWith("CONNECT\n").contains("\nlogin:alice\n");
		assertThat(destination.isHealthy()).isTrue();
	}

	@Test
	public void shouldFailWhenTheBrokerRefusesTheConnection() throws Exception {

		// arrange

		useSocket(Socket.class, "ERROR\nmessage:denied\n\naccess refused\0");

		// act

		var thrown = catchThrowable(() -> destination.doInitialize());

		// assert

		assertThat(thrown).hasMessage("STOMP connection refused: ERROR : denied : access refused");
	}

	@Test
	public void shouldVerifyTheHostnameOfTlsSocketsOnlyWhenAsked() throws Exception {

		for (var verifyHostname : new boolean[] { true, false }) {

			// arrange

			var socket = useSocket(SSLSocket.class, CONNECTED);
			when(tls.isVerifyHostname()).thenReturn(verifyHostname);
			when(socket.getSSLParameters()).thenReturn(new SSLParameters());

			// act

			destination.doInitialize();

			// assert

			if (verifyHostname) {
				verify(socket).setSSLParameters(argThat(parameters -> "HTTPS".equals(parameters.getEndpointIdentificationAlgorithm())));
			} else {
				verify(socket, never()).setSSLParameters(any());
			}
		}
	}
}
