package io.github.fortunen.kete.integrationtests.postgresqlnotifydestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.postgresql.PGConnection;
import org.postgresql.PGNotification;

import io.github.fortunen.kete.TlsMaterial;

public class sendTests extends TestBase {

	@Test
	public void shouldSend_NonTls() throws Exception {

		// arrange

		start(createContainer());
		initializeDestination(Map.of());

		var listener = listen();

		// act

		destination.send(createMessage("a\0b \uD83D\uDE00 '); DROP TABLE x; --".getBytes(StandardCharsets.UTF_8)));

		// assert

		assertThat(receive(listener)).containsExactly("a\uFFFDb \uD83D\uDE00 '); DROP TABLE x; --");
	}

	@Test
	public void shouldSend_Tls() throws Exception {

		// arrange

		var tls = TlsMaterial.builder()
			.withEnabled(true)
			.withTrustStorePassword("changeit")
			.withKeyStorePassword("changeit")
			.withKeyPassword("changeit")
			.withServerHostNames(new String[] { "localhost", "127.0.0.1", "host.docker.internal" })
			.build();

		start(createContainer().withTls(tls, false));
		initializeDestination(Map.of(
			"tls.enabled", true,
			"tls.verify-hostname", true,
			"tls.trust-store.loader.kind", "jks-file-path",
			"tls.trust-store.loader.path", tls.getTrustStoreFilePath(),
			"tls.trust-store.password", tls.getTrustStorePassword()
		));

		var listener = listen();

		// act

		destination.send(createMessage("{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8)));

		// assert

		assertThat(receive(listener)).containsExactly("{\"type\":\"LOGIN\"}");
	}

	@Test
	public void shouldSend_TlsWhenCertificateIsForAnotherHost() throws Exception {

		// arrange

		var tls = TlsMaterial.builder()
			.withEnabled(true)
			.withTrustStorePassword("changeit")
			.withKeyStorePassword("changeit")
			.withKeyPassword("changeit")
			.withServerHostNames(new String[] { "other-host.example" })
			.build();

		start(createContainer().withTls(tls, false));
		initializeDestination(Map.of(
			"tls.enabled", true,
			"tls.trust-store.loader.kind", "jks-file-path",
			"tls.trust-store.loader.path", tls.getTrustStoreFilePath(),
			"tls.trust-store.password", tls.getTrustStorePassword()
		));

		var listener = listen();

		// act

		destination.send(createMessage("{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8)));

		// assert

		assertThat(receive(listener)).containsExactly("{\"type\":\"LOGIN\"}");
	}

	@Test
	public void shouldNotSend_TlsWhenCertificateIsForAnotherHostAndVerifyHostnameIsTrue() throws Exception {

		// arrange

		var tls = TlsMaterial.builder()
			.withEnabled(true)
			.withTrustStorePassword("changeit")
			.withKeyStorePassword("changeit")
			.withKeyPassword("changeit")
			.withServerHostNames(new String[] { "other-host.example" })
			.build();

		start(createContainer().withTls(tls, false));

		var settings = Map.<String, Object>of(
			"tls.enabled", true,
			"tls.verify-hostname", true,
			"tls.trust-store.loader.kind", "jks-file-path",
			"tls.trust-store.loader.path", tls.getTrustStoreFilePath(),
			"tls.trust-store.password", tls.getTrustStorePassword()
		);

		// act

		var thrown = catchThrowable(() -> {
			initializeDestination(settings);
			destination.send(createMessage("{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8)));
		});

		// assert

		assertThat(thrown).hasStackTraceContaining("No subject alternative");
	}

	@Test
	public void shouldSend_mTls() throws Exception {

		// arrange

		var tls = TlsMaterial.builder()
			.withEnabled(true)
			.withTrustStorePassword("changeit")
			.withKeyStorePassword("changeit")
			.withKeyPassword("changeit")
			.withServerHostNames(new String[] { "localhost", "127.0.0.1", "host.docker.internal" })
			.build();

		start(createContainer().withTls(tls, true));
		initializeDestination(Map.of(
			"tls.enabled", true,
			"tls.trust-store.loader.kind", "jks-file-base64",
			"tls.trust-store.loader.base64", tls.getTrustStoreBase64(),
			"tls.trust-store.password", tls.getTrustStorePassword(),
			"tls.key-store.loader.kind", "jks-file-base64",
			"tls.key-store.loader.base64", tls.getKeyStoreBase64(),
			"tls.key-store.password", tls.getKeyStorePassword(),
			"tls.key-password", tls.getKeyPassword()
		));

		var listener = listen();

		// act

		destination.send(createMessage("{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8)));

		// assert

		assertThat(receive(listener)).containsExactly("{\"type\":\"LOGIN\"}");
	}

	private Connection listen() throws SQLException {

		var connection = container.connect();

		try (var statement = connection.createStatement()) {
			statement.execute("LISTEN \"" + CHANNEL + "\"");
		}

		return connection;
	}

	private static List<String> receive(Connection listener) throws SQLException {
		try (listener) {
			return Arrays.stream(listener.unwrap(PGConnection.class).getNotifications(30_000)).map(PGNotification::getParameter).toList();
		}
	}
}
