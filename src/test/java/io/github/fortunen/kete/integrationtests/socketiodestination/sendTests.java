package io.github.fortunen.kete.integrationtests.socketiodestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.destinations.socketio.SocketIODestination;

public class sendTests extends TestBase {

	@Test
	public void shouldSend_NonTls() throws Exception {

		// arrange

		startServer();
		configureDestination();
		destination.initialize();

		var message = createMessage(
			"test-event-id", "LOGIN", "application/json",
			"{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8)
		);

		// act

		destination.send(message);

		// assert — query the server's /events endpoint to verify the event was received

		await().atMost(Duration.ofMinutes(5)).pollInterval(Duration.ofSeconds(2)).ignoreExceptions().until(() -> !getReceivedEvents().isEmpty());

		var events = getReceivedEvents();
		assertThat(events)
			.as("Server logs: " + getContainerLogs())
			.hasSize(1);
		assertThat(events.getFirst()).isEqualTo("{\"type\":\"LOGIN\"}");
	}

	@Test
	public void shouldSend_Tls() throws Exception {

		// arrange

		var tls = TlsMaterial.builder()
			.withEnabled(true)
			.withTrustStorePassword("changeit").withKeyStorePassword("changeit").withKeyPassword("changeit")
			.withServerHostNames(new String[] { "localhost", "127.0.0.1", "host.docker.internal", "kubernetes.docker.internal" })
			.build();

		startServerWithTls(tls, false);
		configureDestinationWithTls(tls);
		destination.initialize();

		var message = createMessage(
			"test-event-id", "LOGIN", "application/json",
			"{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8)
		);

		// act

		destination.send(message);

		// assert — query the server's plain HTTP endpoint to verify

		await().atMost(Duration.ofMinutes(5)).pollInterval(Duration.ofSeconds(2)).ignoreExceptions().until(() -> !getReceivedEvents().isEmpty());

		var events = getReceivedEvents();
		assertThat(events)
			.as("Server logs: " + getContainerLogs())
			.hasSize(1);
		assertThat(events.getFirst()).isEqualTo("{\"type\":\"LOGIN\"}");
	}

	@Test
	public void shouldSend_mTls() throws Exception {

		// arrange

		var tls = TlsMaterial.builder()
			.withEnabled(true)
			.withTrustStorePassword("changeit").withKeyStorePassword("changeit").withKeyPassword("changeit")
			.withServerHostNames(new String[] { "localhost", "127.0.0.1", "host.docker.internal", "kubernetes.docker.internal" })
			.build();

		startServerWithTls(tls, true);
		configureDestinationWithMtls(tls);
		destination.initialize();

		var message = createMessage(
			"test-event-id", "LOGIN", "application/json",
			"{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8)
		);

		// act

		destination.send(message);

		// assert — query the server's plain HTTP endpoint to verify

		await().atMost(Duration.ofMinutes(5)).pollInterval(Duration.ofSeconds(2)).ignoreExceptions().until(() -> !getReceivedEvents().isEmpty());

		var events = getReceivedEvents();
		assertThat(events)
			.as("Server logs: " + getContainerLogs())
			.hasSize(1);
		assertThat(events.getFirst()).isEqualTo("{\"type\":\"LOGIN\"}");
	}

	@Test
	public void shouldKeepTheHeadersOfEachRouteWhenSeveralSendToOneServer() throws Exception {

		// arrange

		startServer();

		var destinations = new ArrayList<SocketIODestination>();

		for (var tenant : List.of("tenant-a", "tenant-b", "tenant-c")) {
			destinations.add(createDestination(Map.of("namespace", tenant, "headers.x-tenant", tenant)));
		}

		var message = createMessage(
			"test-event-id", "LOGIN", "application/json",
			"{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8)
		);

		try {

			// act

			for (var tenantDestination : destinations) {
				tenantDestination.initialize();
				tenantDestination.send(message);
			}

			// assert

			await().atMost(Duration.ofMinutes(1)).pollInterval(Duration.ofSeconds(1)).ignoreExceptions().until(() -> getReceivedEvents().size() >= 3);

			assertThat(getReceivedEvents()).containsExactlyInAnyOrder("/tenant-a tenant-a", "/tenant-b tenant-b", "/tenant-c tenant-c");

		} finally {
			destinations.forEach(SocketIODestination::close);
		}
	}
}
