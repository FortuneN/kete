package io.github.fortunen.kete.unittests.destinations.zeromqdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.zeromq.SocketType;
import org.zeromq.ZContext;
import org.zeromq.ZMQ;

import io.github.fortunen.kete.destinations.zeromq.ZeroMQDestination;
import io.github.fortunen.kete.destinations.zeromq.ZeroMQDestinationConfig;

public class initializeTests {

	private ZMQ.Socket socket;
	private ZeroMQDestination destination;
	private ZeroMQDestinationConfig config;

	@BeforeEach
	void setUp() {

		socket = mock(ZMQ.Socket.class);
		config = mock(ZeroMQDestinationConfig.class);

		when(socket.bind(anyString())).thenReturn(true);
		when(socket.connect(anyString())).thenReturn(true);
		when(socket.setLinger(anyInt())).thenReturn(true);
		when(socket.setSndHWM(anyInt())).thenReturn(true);
		when(socket.setSendTimeOut(anyInt())).thenReturn(true);

		when(config.getLinger()).thenReturn(1000);
		when(config.getEndpoint()).thenReturn("tcp://broker:5555");
		when(config.getSocketTypeValue()).thenReturn(SocketType.PUB);
		when(config.getConnectionMode()).thenReturn(ZeroMQDestinationConfig.CONNECT);

		destination = new ZeroMQDestination();
		destination.setConfig(config);
	}

	private void initialize() {
		try (var contexts = mockConstruction(ZContext.class, (context, settings) -> when(context.createSocket(SocketType.PUB)).thenReturn(socket))) {
			destination.doInitialize();
		}
	}

	@Test
	public void shouldConnectWithSocketDefaults() {

		// act

		initialize();

		// assert

		verify(socket).setLinger(1000);
		verify(socket).connect("tcp://broker:5555");
		verify(socket, never()).bind(anyString());
		verify(socket, never()).setSndHWM(anyInt());
		verify(socket, never()).setSendTimeOut(anyInt());
		verify(socket, never()).setCurveServerKey(any());
	}

	@Test
	public void shouldBindWhenConnectionModeIsBind() {

		// arrange

		when(config.getConnectionMode()).thenReturn(ZeroMQDestinationConfig.BIND);

		// act

		initialize();

		// assert

		verify(socket).bind("tcp://broker:5555");
		verify(socket, never()).connect(anyString());
	}

	@Test
	public void shouldApplyConfiguredSendLimits() {

		// arrange

		when(config.isHasSendHighWaterMark()).thenReturn(true);
		when(config.getSendHighWaterMark()).thenReturn(500);
		when(config.isHasSendTimeout()).thenReturn(true);
		when(config.getSendTimeoutSeconds()).thenReturn(3);

		// act

		initialize();

		// assert

		verify(socket).setSndHWM(500);
		verify(socket).setSendTimeOut(3000);
	}

	@Test
	public void shouldApplyCurveKeys() {

		// arrange

		var serverKey = new byte[] { 1 };
		var publicKey = new byte[] { 2 };
		var secretKey = new byte[] { 3 };
		when(config.isCurveEnabled()).thenReturn(true);
		when(config.getCurveServerKey()).thenReturn(serverKey);
		when(config.getCurvePublicKey()).thenReturn(publicKey);
		when(config.getCurveSecretKey()).thenReturn(secretKey);

		// act

		initialize();

		// assert

		verify(socket).setCurveServerKey(serverKey);
		verify(socket).setCurvePublicKey(publicKey);
		verify(socket).setCurveSecretKey(secretKey);
	}

	@Test
	public void shouldUseConfiguredEnvelope() {

		// arrange

		when(config.isHasEnvelope()).thenReturn(true);
		when(config.isEnvelopeTemplated()).thenReturn(true);
		when(config.getEnvelope()).thenReturn("keycloak.${realmLowerCase}");

		// act

		initialize();

		// assert

		assertThat(destination.isHasEnvelope()).isTrue();
		assertThat(destination.isEnvelopeTemplated()).isTrue();
		assertThat(destination.getEnvelope()).isEqualTo("keycloak.${realmLowerCase}");
	}

	@Test
	public void shouldFailWhenLingerIsRefused() {

		// arrange

		when(socket.setLinger(anyInt())).thenReturn(false);

		// act

		var thrown = catchThrowable(() -> initialize());

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("failed to set linger");
	}

	@Test
	public void shouldFailWhenSendHighWaterMarkIsRefused() {

		// arrange

		when(config.isHasSendHighWaterMark()).thenReturn(true);
		when(socket.setSndHWM(anyInt())).thenReturn(false);

		// act

		var thrown = catchThrowable(() -> initialize());

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("failed to set send-high-water-mark");
	}

	@Test
	public void shouldFailWhenSendTimeoutIsRefused() {

		// arrange

		when(config.isHasSendTimeout()).thenReturn(true);
		when(socket.setSendTimeOut(anyInt())).thenReturn(false);

		// act

		var thrown = catchThrowable(() -> initialize());

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("failed to set send-timeout-seconds");
	}

	@Test
	public void shouldFailWhenEndpointCannotBeConnected() {

		// arrange

		when(socket.connect(anyString())).thenReturn(false);

		// act

		var thrown = catchThrowable(() -> initialize());

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("failed to connect to tcp://broker:5555");
	}

	@Test
	public void shouldFailWhenEndpointCannotBeBound() {

		// arrange

		when(config.getConnectionMode()).thenReturn(ZeroMQDestinationConfig.BIND);
		when(socket.bind(anyString())).thenReturn(false);

		// act

		var thrown = catchThrowable(() -> initialize());

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("failed to bind to tcp://broker:5555");
	}
}
