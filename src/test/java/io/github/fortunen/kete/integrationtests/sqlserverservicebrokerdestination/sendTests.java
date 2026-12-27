package io.github.fortunen.kete.integrationtests.sqlserverservicebrokerdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.awaitility.Awaitility.await;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.testutils.SqlserverTestContainer;

public class sendTests extends TestBase {

	private static final List<String> END_DIALOG = List.of(SqlserverTestContainer.END_DIALOG, "");

	private static TlsMaterial createTls(String... serverHostNames) {
		return TlsMaterial.builder()
			.withEnabled(true)
			.withTrustStorePassword("changeit")
			.withKeyStorePassword("changeit")
			.withKeyPassword("changeit")
			.withServerHostNames(serverHostNames)
			.build();
	}

	@Test
	public void shouldSend_NonTls() throws Exception {

		// arrange

		start(new SqlserverTestContainer());
		initializeDestination(Map.of());

		var body = "{\"username\":\"a\0b \u00FC \uD83D\uDE00\"}";
		var largeBody = "{\"representation\":\"" + "x".repeat(1_000_000) + "\"}";

		// act

		destination.send(createMessage(body.getBytes(StandardCharsets.UTF_8)));
		destination.send(createMessage(largeBody.getBytes(StandardCharsets.UTF_8)));

		// assert

		assertThat(container.readQueue(SERVICE)).containsExactly(List.of("DEFAULT", body), END_DIALOG, List.of("DEFAULT", largeBody), END_DIALOG);
		assertThat(container.readQueue(SqlserverTestContainer.FROM_SERVICE)).isEmpty();
		assertThat(destination.isHealthy()).isTrue();
	}

	@Test
	public void shouldSend_Tls() throws Exception {

		// arrange

		var tls = createTls("localhost", "127.0.0.1", "host.docker.internal");

		start(new SqlserverTestContainer().withTls(tls));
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

		assertThat(container.readQueue(SERVICE)).containsExactly(List.of("DEFAULT", "{\"type\":\"LOGIN\"}"), END_DIALOG);
		assertThat(destination.isHealthy()).isTrue();
	}

	@Test
	public void shouldSend_TlsWhenCertificateIsForAnotherHost() throws Exception {

		// arrange

		var tls = createTls("other-host.example");

		start(new SqlserverTestContainer().withTls(tls));
		initializeDestination(Map.of(
			"tls.enabled", true,
			"tls.trust-store.loader.kind", "jks-file-path",
			"tls.trust-store.loader.path", tls.getTrustStoreFilePath(),
			"tls.trust-store.password", tls.getTrustStorePassword()
		));

		// act

		destination.send(createMessage("{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8)));

		// assert

		assertThat(container.readQueue(SERVICE)).containsExactly(List.of("DEFAULT", "{\"type\":\"LOGIN\"}"), END_DIALOG);
	}

	@Test
	public void shouldNotSend_TlsWhenCertificateIsForAnotherHostAndVerifyHostnameIsTrue() throws Exception {

		// arrange

		var tls = createTls("other-host.example");

		start(new SqlserverTestContainer().withTls(tls));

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

	// SQL Server reports neither of these by itself: the event would wait for the missing service, or disappear when its contract is refused

	@Test
	public void shouldNotSend_WhenServiceIsMissingOrRefusesTheContract() throws Exception {

		// arrange

		start(new SqlserverTestContainer());
		container.execute(SqlserverTestContainer.DATABASE, "ALTER SERVICE [" + SERVICE + "] (DROP CONTRACT [DEFAULT])");
		initializeDestination(Map.of("to-service", "${kindLowerCase}-service"));

		// act

		var missing = catchThrowable(() -> destination.send(createMessage("{}".getBytes(StandardCharsets.UTF_8))));

		destination.close();
		initializeDestination(Map.of());

		var refused = catchThrowable(() -> destination.send(createMessage("{}".getBytes(StandardCharsets.UTF_8))));

		container.execute(SqlserverTestContainer.DATABASE, SqlserverTestContainer.createServiceSql("event-service"));
		container.execute(SqlserverTestContainer.DATABASE, "ALTER SERVICE [" + SERVICE + "] (ADD CONTRACT [DEFAULT])");
		destination.send(createMessage("{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8)));

		// assert - nothing of the failed events is left behind, or a retry would deliver them twice

		assertThat(missing).hasMessageStartingWith("The target service name could not be found.");
		assertThat(refused).hasMessageStartingWith("The service test-service refused the event. Does it support the contract DEFAULT?");
		assertThat(container.readQueue(SERVICE)).containsExactly(List.of("DEFAULT", "{\"type\":\"LOGIN\"}"), END_DIALOG);
		assertThat(container.readQueue("event-service")).isEmpty();
		assertThat(container.readQueue(SqlserverTestContainer.FROM_SERVICE)).isEmpty();
	}

	// SQL Server disables a queue by itself when a consumer keeps failing on a message

	@Test
	public void shouldSend_WhenQueueIsDisabledUntilLater() throws Exception {

		// arrange

		start(new SqlserverTestContainer());
		container.execute(SqlserverTestContainer.DATABASE, "ALTER QUEUE [" + SERVICE + "] WITH STATUS = OFF");
		initializeDestination(Map.of());

		// act

		destination.send(createMessage("{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8)));
		destination.close();
		container.execute(SqlserverTestContainer.DATABASE, "ALTER QUEUE [" + SERVICE + "] WITH STATUS = ON");

		// assert

		await().atMost(Duration.ofMinutes(2)).pollInterval(Duration.ofSeconds(1)).until(() -> container.readQueue(SERVICE).size() == 2);
		assertThat(container.readQueue(SERVICE)).containsExactly(List.of("DEFAULT", "{\"type\":\"LOGIN\"}"), END_DIALOG);
	}
}
