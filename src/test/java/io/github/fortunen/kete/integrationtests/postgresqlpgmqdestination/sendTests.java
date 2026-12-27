package io.github.fortunen.kete.integrationtests.postgresqlpgmqdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;

public class sendTests extends TestBase {

	@Test
	public void shouldSend_NonTls() throws Exception {

		// arrange

		start(createContainer());
		initializeDestination(Map.of("headers.x-source", "keycloak"));

		// act

		destination.send(createMessage("{\"username\":\"a\\u0000b\\ud800c\\\\u0000 \uD83D\uDE00\"}".getBytes(StandardCharsets.UTF_8)));

		// assert

		assertThat(container.readQueue(QUEUE)).containsExactly(List.of(
			"{\"username\": \"a\uFFFDb\uFFFDc\\\\u0000 \uD83D\uDE00\"}",
			"{\"x-source\": \"keycloak\", \"eventkind\": \"EVENT\", \"eventtype\": \"LOGIN\", \"contenttype\": \"application/json\"}",
			"object"
		));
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

		// act

		destination.send(createMessage("{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8)));

		// assert

		assertThat(container.readQueue(QUEUE)).containsExactly(List.of(
			"{\"type\": \"LOGIN\"}",
			"{\"eventkind\": \"EVENT\", \"eventtype\": \"LOGIN\", \"contenttype\": \"application/json\"}",
			"object"
		));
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

		// act

		destination.send(createMessage("{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8)));

		// assert

		assertThat(container.readQueue(QUEUE)).containsExactly(List.of(
			"{\"type\": \"LOGIN\"}",
			"{\"eventkind\": \"EVENT\", \"eventtype\": \"LOGIN\", \"contenttype\": \"application/json\"}",
			"object"
		));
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

		// act

		destination.send(createMessage("{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8)));

		// assert

		assertThat(container.readQueue(QUEUE)).containsExactly(List.of(
			"{\"type\": \"LOGIN\"}",
			"{\"eventkind\": \"EVENT\", \"eventtype\": \"LOGIN\", \"contenttype\": \"application/json\"}",
			"object"
		));
	}
}
