package io.github.fortunen.kete.integrationtests.azurestoragequeuedestination;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.Timeout.ThreadMode;

import io.github.fortunen.kete.TlsMaterial;

public class sendTests extends TestBase {

	@Test
	public void shouldSend_NonTls() throws Exception {

		// arrange

		startAzurite();
		createQueue("my-queue");
		configureDestination("my-queue");
		destination.initialize();

		var message = createMessage(
			"test-event-id", "LOGIN", "application/json",
			"{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8)
		);

		// act

		destination.send(message);

		// assert

		var body = peekMessage("my-queue");
		assertThat(body).isEqualTo("{\"type\":\"LOGIN\"}");
	}

	@Test
	public void shouldSend_Tls() throws Exception {

		// arrange

		var tls = TlsMaterial.builder()
			.withEnabled(true)
			.withTrustStorePassword("changeit").withKeyStorePassword("changeit").withKeyPassword("changeit")
			.withServerHostNames(new String[] { "localhost", "127.0.0.1", "host.docker.internal", "kubernetes.docker.internal" })
			.build();

		startAzuriteWithTls(tls);
		createQueue("my-queue");
		configureDestinationWithTls("my-queue", tls);
		destination.initialize();

		var message = createMessage(
			"test-event-id", "LOGIN", "application/json",
			"{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8)
		);

		// act

		destination.send(message);

		// assert - read directly from Azurite (plain HTTP) to verify

		var body = peekMessage("my-queue");
		assertThat(body).isEqualTo("{\"type\":\"LOGIN\"}");
	}

	@Test
	public void shouldSend_mTls() throws Exception {

		// arrange

		var tls = TlsMaterial.builder()
			.withEnabled(true)
			.withTrustStorePassword("changeit").withKeyStorePassword("changeit").withKeyPassword("changeit")
			.withServerHostNames(new String[] { "localhost", "127.0.0.1", "host.docker.internal", "kubernetes.docker.internal" })
			.build();

		startAzuriteWithTls(tls);
		createQueue("my-queue");
		configureDestinationWithMtls("my-queue", tls);
		destination.initialize();

		var message = createMessage(
			"test-event-id", "LOGIN", "application/json",
			"{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8)
		);

		// act

		destination.send(message);

		// assert - read directly from Azurite (plain HTTP) to verify

		var body = peekMessage("my-queue");
		assertThat(body).isEqualTo("{\"type\":\"LOGIN\"}");
	}

	@Test
	@Timeout(value = 90, threadMode = ThreadMode.SEPARATE_THREAD)
	public void shouldStopWaitingForAServiceThatAcceptsTheEventAndNeverAnswers() throws Exception {

		// arrange

		configureDestinationWithSilentService(Map.of("response-timeout-seconds", 1));
		destination.initialize();

		var message = createMessage("test-event-id", "LOGIN", "application/json", "{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8));

		// act

		var sender = Thread.ofPlatform().daemon().start(() -> destination.send(message));

		// assert

		var startUpCheck = mockServer.takeRequest(10, TimeUnit.SECONDS);
		var firstAttempt = mockServer.takeRequest(10, TimeUnit.SECONDS);
		var secondAttempt = mockServer.takeRequest(30, TimeUnit.SECONDS);

		assertThat(startUpCheck.getMethod()).isEqualTo("GET");
		assertThat(firstAttempt.getMethod()).isEqualTo("POST");
		assertThat(secondAttempt).as("The Azure SDK alone waits 60 seconds before it tries again").isNotNull();
		assertThat(secondAttempt.getMethod()).isEqualTo("POST");

		// cleanup

		sender.interrupt();
	}
}
