package io.github.fortunen.kete.unittests.destinations.socketiodestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.nimbusds.oauth2.sdk.token.BearerAccessToken;

import io.github.fortunen.kete.OAuthMaterial;
import io.github.fortunen.kete.destinations.socketio.SocketIODestination;
import io.github.fortunen.kete.destinations.socketio.SocketIODestinationConfig;
import io.socket.client.IO;
import io.socket.client.Socket;
import io.socket.emitter.Emitter;

public class initializeTests {

	private Socket socket;
	private IO.Options options;
	private SocketIODestination destination;
	private SocketIODestinationConfig config;

	@BeforeEach
	void setUp() {

		options = new IO.Options();
		socket = mock(Socket.class);
		config = mock(SocketIODestinationConfig.class);
		when(config.getOptions()).thenReturn(options);
		when(config.getSocketUrl()).thenReturn("http://localhost:3000");

		destination = new SocketIODestination();
		destination.setConfig(config);
	}

	private Throwable initialize() {

		try (var io = mockStatic(IO.class)) {
			io.when(() -> IO.socket(URI.create("http://localhost:3000"), options)).thenReturn(socket);
			return catchThrowable(() -> destination.doInitialize());
		}
	}

	private void acceptConnections() {

		when(config.getTimeoutSeconds()).thenReturn(5);
		when(socket.on(eq(Socket.EVENT_CONNECT), any())).thenAnswer(registration -> {

			when(socket.connect()).thenAnswer(connection -> {
				registration.<Emitter.Listener>getArgument(1).call();
				return socket;
			});

			return socket;
		});
	}

	@Test
	public void shouldSucceedOnceTheServerAcceptsTheConnection() {

		// arrange

		acceptConnections();

		// act

		var thrown = initialize();

		// assert

		assertThat(thrown).isNull();
		assertThat(destination.getSocket()).isSameAs(socket);
		assertThat(options.extraHeaders).isNull();
	}

	@Test
	public void shouldFailWhenTheServerDoesNotAnswerInTime() {

		// act

		var thrown = initialize();

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("failed to connect to Socket.IO server within 0 seconds");
	}

	@Test
	public void shouldAuthenticateWithTheOAuthTokenNextToTheCustomHeaders() {

		// arrange

		var oauth = mock(OAuthMaterial.class);
		when(config.getOauth()).thenReturn(oauth);
		when(config.isOauthEnabled()).thenReturn(true);
		when(oauth.getAccessToken()).thenReturn(new BearerAccessToken("token-1"));
		acceptConnections();

		// act

		var withoutCustomHeaders = initialize();
		var headers = options.extraHeaders;
		options.extraHeaders = new HashMap<>(Map.of("x-source", List.of("keycloak")));
		var withCustomHeaders = initialize();

		// assert

		assertThat(withoutCustomHeaders).isNull();
		assertThat(withCustomHeaders).isNull();
		assertThat(headers).containsOnly(Map.entry("Authorization", List.of("Bearer token-1")));
		assertThat(options.extraHeaders).containsOnly(Map.entry("Authorization", List.of("Bearer token-1")), Map.entry("x-source", List.of("keycloak")));
	}
}
