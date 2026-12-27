package io.github.fortunen.kete.integrationtests.sqlserverservicebrokerdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.awaitility.Awaitility.await;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.destinations.sqlserverservicebroker.SqlserverServiceBrokerDestination;
import io.github.fortunen.kete.testutils.SqlserverTestContainer;
import io.github.fortunen.kete.utils.SqlserverUtils;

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
		assertThat(refused).hasMessageStartingWith("The service test-service refused the event. Does it support the contract DEFAULT, and does the message type DEFAULT accept the content?");
		assertThat(container.readQueue(SERVICE)).containsExactly(List.of("DEFAULT", "{\"type\":\"LOGIN\"}"), END_DIALOG);
		assertThat(container.readQueue("event-service")).isEmpty();
		assertThat(container.readQueue(SqlserverTestContainer.FROM_SERVICE)).isEmpty();
	}

	// SQL Server would keep these events until somebody corrects the settings, and nobody would know

	@Test
	public void shouldNotSend_WhenServiceCannotBeReached() throws Exception {

		// arrange

		start(new SqlserverTestContainer());
		container.execute("master", "CREATE DATABASE other");
		container.execute("other", "CREATE QUEUE [other-service]; CREATE SERVICE [other-service] ON QUEUE [other-service] ([DEFAULT]); GRANT SEND ON SERVICE::[other-service] TO public");
		container.execute(SqlserverTestContainer.DATABASE, "CREATE ROUTE [route] WITH SERVICE_NAME = 'event-service', ADDRESS = 'LOCAL'");
		initializeDestination(Map.of("to-service", "other-service"));

		// act

		var inOtherDatabase = catchThrowable(() -> destination.send(createMessage("{}".getBytes(StandardCharsets.UTF_8))));

		destination.close();
		initializeDestination(Map.of("to-service", "event-service"));

		var missingWithRoute = catchThrowable(() -> destination.send(createMessage("{}".getBytes(StandardCharsets.UTF_8))));

		container.execute(SqlserverTestContainer.DATABASE, "DROP ROUTE [AutoCreatedLocal]; DROP ROUTE [route]");

		var withoutRoute = catchThrowable(() -> destination.send(createMessage("{}".getBytes(StandardCharsets.UTF_8))));

		container.execute(SqlserverTestContainer.DATABASE, "ALTER DATABASE [" + SqlserverTestContainer.DATABASE + "] SET DISABLE_BROKER WITH ROLLBACK IMMEDIATE");
		destination.close();
		initializeDestination(Map.of());

		var withoutBroker = catchThrowable(() -> destination.send(createMessage("{}".getBytes(StandardCharsets.UTF_8))));

		// assert

		assertThat(inOtherDatabase).hasMessageStartingWith("An exception occurred while enqueueing a message in the target queue. Error: 916, State: 3.");
		assertThat(missingWithRoute).hasMessageStartingWith("The target service name matched a LOCAL route, but there is no service by that name in the local SQL Server instance.");
		assertThat(withoutRoute).hasMessageStartingWith("No route matches the destination service name for this conversation.");
		assertThat(withoutBroker).hasMessageStartingWith("The broker is disabled in the sender's database.");
		assertThat(container.count(SqlserverTestContainer.DATABASE, "sys.transmission_queue")).isZero();
		assertThat(container.count(SqlserverTestContainer.DATABASE, "sys.conversation_endpoints")).isZero();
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

	@Test
	public void shouldNotSend_WhenServerRequiresTlsAndTlsIsNotEnabled() throws Exception {

		// arrange

		start(new SqlserverTestContainer().withTls(createTls("localhost", "127.0.0.1")));

		// act

		var thrown = catchThrowable(() -> {
			initializeDestination(Map.of());
			destination.send(createMessage("{}".getBytes(StandardCharsets.UTF_8)));
		});

		// assert

		assertThat(thrown).hasStackTraceContaining("unable to find valid certification path to requested target");
	}

	@Test
	public void shouldSend_WhenNamesHaveSpecialCharacters() throws Exception {

		// arrange

		var service = "//example.com/Keycloak's \u00FC \uD83D\uDE00 100%s [events]; DROP";
		var identifier = "[" + service.replace("]", "]]") + "]";

		start(new SqlserverTestContainer());
		container.execute(SqlserverTestContainer.DATABASE, "CREATE MESSAGE TYPE " + identifier + " VALIDATION = NONE");
		container.execute(SqlserverTestContainer.DATABASE, "CREATE CONTRACT " + identifier + " (" + identifier + " SENT BY INITIATOR)");
		container.execute(SqlserverTestContainer.DATABASE, "CREATE SERVICE " + identifier + " ON QUEUE [" + SERVICE + "] (" + identifier + ")");
		initializeDestination(Map.of("to-service", service, "contract", service, "message-type", service));

		// act

		destination.send(createMessage("{}".getBytes(StandardCharsets.UTF_8)));
		destination.close();
		initializeDestination(Map.of("to-service", service));

		var refused = catchThrowable(() -> destination.send(createMessage("{}".getBytes(StandardCharsets.UTF_8))));

		// assert

		assertThat(refused).hasMessageStartingWith("The service " + service + " refused the event.");
		assertThat(container.readQueue(SERVICE)).containsExactly(List.of(service, "{}"), END_DIALOG);
	}

	// a consumer can be done with the event before KETE looks whether it arrived; taking its error for a refusal would send the event again

	@Test
	public void shouldSend_WhenConsumerEndsWithAnErrorAtOnce() throws Exception {

		// arrange

		start(new SqlserverTestContainer());
		initializeDestination(Map.of());

		var paused = SqlserverServiceBrokerDestination.SQL.replace("COMMIT;", "COMMIT; WAITFOR DELAY '00:00:03';");
		var consumer = CompletableFuture.runAsync(() -> container.failNextMessage(SERVICE));

		// act

		SqlserverUtils.execute(destination.getConnection(), 30, paused, SqlserverTestContainer.FROM_SERVICE, SERVICE, "DEFAULT", "DEFAULT", "{}".getBytes(StandardCharsets.UTF_8));
		consumer.get(1, TimeUnit.MINUTES);

		// assert

		assertThat(paused).contains("WAITFOR DELAY '00:00:03'");
		assertThat(container.readQueue(SERVICE)).isEmpty();
		assertThat(container.readQueue(SqlserverTestContainer.FROM_SERVICE)).isEmpty();
	}
}
