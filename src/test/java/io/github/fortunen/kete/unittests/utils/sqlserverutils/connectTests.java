package io.github.fortunen.kete.unittests.utils.sqlserverutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.nio.charset.StandardCharsets;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Duration;
import java.util.Properties;

import org.junit.jupiter.api.Test;

import com.microsoft.sqlserver.jdbc.SQLServerDriver;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.testutils.FakeSqlserver;
import io.github.fortunen.kete.testutils.SilentServer;
import io.github.fortunen.kete.utils.SqlserverUtils;

public class connectTests {

	private static final byte TLS_HANDSHAKE = 0x16;
	private static final byte WITH_ENCRYPTION = 1;
	private static final byte WITHOUT_ENCRYPTION = 0;

	private static SqlserverUtils.ConnectionMaterial createMaterial(int port, int connectionTimeoutSeconds, boolean tlsEnabled) {
		return SqlserverUtils.createConnectionMaterial(new SqlserverUtils.Settings("127.0.0.1", port, "events", "user", "secret", "my-client", 5, connectionTimeoutSeconds), TlsMaterial.builder().withEnabled(tlsEnabled).build());
	}

	@Test
	public void shouldLogInWithoutTlsAndKeepTheSocketOfTheConnection() throws Exception {

		// arrange

		try (var server = new FakeSqlserver(FakeSqlserver.ENCRYPTION_NOT_SUPPORTED)) {

			// act

			try (var connection = SqlserverUtils.connect(createMaterial(server.getPort(), 5, false))) {

				// assert

				assertThat(connection.connection().isClosed()).isFalse();
				assertThat(connection.socket().getPort()).isEqualTo(server.getPort());
				assertThat(SqlserverUtils.isOpen(connection)).isTrue();
			}

			assertThat(server.getRequestedEncryption()).isEqualTo(WITHOUT_ENCRYPTION);
			assertThat(server.getSecondMessage().type()).isEqualTo(FakeSqlserver.LOGIN);
			assertThat(new String(server.getSecondMessage().content(), StandardCharsets.UTF_16LE)).contains("user", "my-client", "events").doesNotContain("secret");
		}
	}

	@Test
	public void shouldCloseTheConnectionAndItsSocket() throws Exception {

		// arrange

		try (var server = new FakeSqlserver(FakeSqlserver.ENCRYPTION_NOT_SUPPORTED)) {

			var connection = SqlserverUtils.connect(createMaterial(server.getPort(), 5, false));

			// act

			connection.close();

			// assert

			assertThat(connection.connection().isClosed()).isTrue();
			assertThat(connection.socket().isClosed()).isTrue();
			assertThat(SqlserverUtils.isOpen(connection)).isFalse();
		}
	}

	@Test
	public void shouldStartTlsWithTheTrustManagerOfTheConnection() throws Exception {

		// arrange

		try (var server = new FakeSqlserver(FakeSqlserver.ENCRYPTION_ON)) {

			var material = createMaterial(server.getPort(), 5, true);
			var properties = (Properties) material.properties().clone();

			// act

			var thrown = catchThrowable(() -> SqlserverUtils.connect(material));

			// assert - the server hangs up after the first message of the TLS handshake

			assertThat(server.getRequestedEncryption()).isEqualTo(WITH_ENCRYPTION);
			assertThat(server.getSecondMessage().type()).isEqualTo(FakeSqlserver.PRE_LOGIN);
			assertThat(server.getSecondMessage().content()[0]).isEqualTo(TLS_HANDSHAKE);
			assertThat(thrown).isInstanceOf(SQLException.class);
			assertThat(material.properties()).isEqualTo(properties);
		}
	}

	@Test
	public void shouldNotSendTheLoginWhenTheServerHasNoTls() throws Exception {

		// arrange

		try (var server = new FakeSqlserver(FakeSqlserver.ENCRYPTION_NOT_SUPPORTED)) {

			// act

			var thrown = catchThrowable(() -> SqlserverUtils.connect(createMaterial(server.getPort(), 5, true)));

			// assert

			assertThat(thrown).isInstanceOf(SQLException.class);
			assertThat(server.getRequestedEncryption()).isEqualTo(WITH_ENCRYPTION);
			assertThat(server.getSecondMessage().content()).isEmpty();
		}
	}

	@Test
	public void shouldGiveUpOnAServerThatNeverAnswers() throws Exception {

		// arrange

		try (var server = new SilentServer()) {

			var start = System.nanoTime();

			// act

			var thrown = catchThrowable(() -> SqlserverUtils.connect(createMaterial(server.getPort(), 1, false)));

			// assert

			assertThat(thrown).isInstanceOf(SQLException.class);
			assertThat(Duration.ofNanos(System.nanoTime() - start)).isBetween(Duration.ofMillis(900), Duration.ofSeconds(4));
		}
	}

	@Test
	public void shouldNotOfferTheDriverToOtherCodeInTheJvm() {

		// arrange

		catchThrowable(() -> SqlserverUtils.connect(null));

		// act

		var drivers = DriverManager.drivers().toList();

		// assert

		assertThat(drivers).doesNotHaveAnyElementsOfTypes(SQLServerDriver.class);
	}

	@Test
	public void shouldThrowWhenMaterialNull() {

		// act

		var thrown = catchThrowable(() -> SqlserverUtils.connect(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("material is required");
	}
}
