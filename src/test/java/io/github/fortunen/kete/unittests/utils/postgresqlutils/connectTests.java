package io.github.fortunen.kete.unittests.utils.postgresqlutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Duration;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;

import javax.net.ssl.SSLSocketFactory;

import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.Test;
import org.postgresql.Driver;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.testutils.FakePostgresql;
import io.github.fortunen.kete.testutils.SilentServer;
import io.github.fortunen.kete.utils.PostgresqlUtils;

public class connectTests {

	private static final int TLS_REQUEST = 80877103;
	private static final int PROTOCOL_VERSION_3 = 196608;
	private static final String UNABLE_TO_CONNECT = "08001";
	private static final String CONNECTION_FAILURE = "08006";

	private static PostgresqlUtils.ConnectionMaterial createMaterial(String host, int port, int connectionTimeoutSeconds) {
		return PostgresqlUtils.createConnectionMaterial(new PostgresqlUtils.Settings(host, port, "events", "user", "secret", "kete", 5, connectionTimeoutSeconds), TlsMaterial.builder().build());
	}

	// the driver translates its messages, so a test can only compare the state

	private static String sqlStateOf(Throwable thrown) {
		return assertThat(thrown).asInstanceOf(InstanceOfAssertFactories.throwable(SQLException.class)).actual().getSQLState();
	}

	// answers the first message of the client with the given bytes, hangs up and returns that message without its length

	private static CompletableFuture<ByteBuffer> answerFirstMessage(ServerSocket serverSocket, byte[] answer) {
		return CompletableFuture.supplyAsync(() -> {
			try (var connection = serverSocket.accept()) {

				var input = connection.getInputStream();
				var length = ByteBuffer.wrap(input.readNBytes(Integer.BYTES)).getInt();
				var message = input.readNBytes(length - Integer.BYTES);

				connection.getOutputStream().write(answer);

				return ByteBuffer.wrap(message);

			} catch (IOException exception) {
				throw new IllegalStateException(exception);
			}
		});
	}

	@Test
	public void shouldLogInWithoutTlsWhenThereIsNoSocketFactory() throws Exception {

		// arrange

		try (var serverSocket = new ServerSocket(0, 0, InetAddress.getLoopbackAddress())) {

			var firstMessage = answerFirstMessage(serverSocket, new byte[0]);

			// act

			var thrown = catchThrowable(() -> PostgresqlUtils.connect(createMaterial("127.0.0.1", serverSocket.getLocalPort(), 5)));

			// assert

			var message = firstMessage.join();
			assertThat(message.getInt()).isEqualTo(PROTOCOL_VERSION_3);
			assertThat(StandardCharsets.UTF_8.decode(message).toString()).contains("user\0user\0", "database\0events\0");
			assertThat(sqlStateOf(thrown)).isEqualTo(UNABLE_TO_CONNECT);
		}
	}

	@Test
	public void shouldReturnTheOpenConnectionWithoutTls() throws Exception {

		// arrange

		try (var server = new FakePostgresql(null)) {

			// act

			try (var connection = PostgresqlUtils.connect(createMaterial("127.0.0.1", server.getPort(), 5))) {

				// assert

				assertThat(connection.isClosed()).isFalse();
				assertThat(server.getLogin().encrypted()).isFalse();
				assertThat(server.getLogin().settings()).contains("user\0user\0", "database\0events\0");
			}
		}
	}

	@Test
	public void shouldReturnTheOpenConnectionWithTls() throws Exception {

		for (var verifyHostname : new boolean[] { false, true }) {

			// arrange

			var tls = TlsMaterial.builder().withEnabled(true).withServerHostNames(new String[] { "127.0.0.1" }).build();
			tls.setVerifyHostname(verifyHostname);

			try (var server = new FakePostgresql(tls)) {

				var material = PostgresqlUtils.createConnectionMaterial(new PostgresqlUtils.Settings("127.0.0.1", server.getPort(), "events", "user", "secret", "kete", 5, 5), tls);

				// act

				try (var connection = PostgresqlUtils.connect(material)) {

					// assert

					assertThat(connection.isClosed()).isFalse();
					assertThat(server.getLogin().encrypted()).isTrue();
					assertThat(server.getLogin().hasClientCertificate()).isTrue();
					assertThat(server.getLogin().settings()).contains("user\0user\0", "database\0events\0");
				}
			}
		}
	}

	@Test
	public void shouldOpenTlsWithTheSocketFactoryOfTheConnection() throws Exception {

		// arrange

		var tls = mock(TlsMaterial.class);
		var socketFactory = mock(SSLSocketFactory.class);
		when(tls.isEnabled()).thenReturn(true);
		when(tls.isVerifyHostname()).thenReturn(true);
		when(tls.getHostnameVerifyingSocketFactory()).thenReturn(socketFactory);
		when(socketFactory.createSocket(any(Socket.class), anyString(), anyInt(), anyBoolean())).thenThrow(new IOException("the factory of this connection"));

		try (var serverSocket = new ServerSocket(0, 0, InetAddress.getLoopbackAddress())) {

			var port = serverSocket.getLocalPort();
			var firstMessage = answerFirstMessage(serverSocket, new byte[] { 'S' });
			var material = PostgresqlUtils.createConnectionMaterial(new PostgresqlUtils.Settings("127.0.0.1", port, "events", "user", "secret", "kete", 5, 5), tls);
			var properties = (Properties) material.properties().clone();

			// act

			var thrown = catchThrowable(() -> PostgresqlUtils.connect(material));

			// assert

			assertThat(firstMessage.join().getInt()).isEqualTo(TLS_REQUEST);
			assertThat(sqlStateOf(thrown)).isEqualTo(CONNECTION_FAILURE);
			assertThat(thrown).hasRootCauseMessage("the factory of this connection");
			verify(socketFactory).createSocket(any(Socket.class), eq("127.0.0.1"), eq(port), eq(true));
			assertThat(material.properties()).isEqualTo(properties);
		}
	}

	@Test
	public void shouldGiveUpOnAServerThatNeverAnswers() throws Exception {

		// arrange

		try (var server = new SilentServer()) {

			var start = System.nanoTime();

			// act

			var thrown = catchThrowable(() -> PostgresqlUtils.connect(createMaterial(server.getHost(), server.getPort(), 1)));

			// assert

			assertThat(sqlStateOf(thrown)).isEqualTo(UNABLE_TO_CONNECT);
			assertThat(Duration.ofNanos(System.nanoTime() - start)).isBetween(Duration.ofMillis(900), Duration.ofSeconds(4));
		}
	}

	@Test
	public void shouldNotOfferTheDriverToOtherCodeInTheJvm() {

		// arrange

		catchThrowable(() -> PostgresqlUtils.connect(null));

		// act

		var drivers = DriverManager.drivers().toList();

		// assert

		assertThat(drivers).doesNotHaveAnyElementsOfTypes(Driver.class);
	}

	@Test
	public void shouldThrowWhenMaterialNull() {

		// act

		var thrown = catchThrowable(() -> PostgresqlUtils.connect(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("material is required");
	}
}
