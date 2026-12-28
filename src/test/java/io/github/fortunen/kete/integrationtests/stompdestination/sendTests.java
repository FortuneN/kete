package io.github.fortunen.kete.integrationtests.stompdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.apache.activemq.transport.stomp.StompConnection;
import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;

public class sendTests extends TestBase {

	@Test
	public void shouldSend_NonTls() throws Exception {

		// arrange

		startActiveMq();
		var stompDestination = "/queue/test-events";
		var map = new HashMap<String, Object>();
		map.put("host", "127.0.0.1");
		map.put("port", String.valueOf(getStompPort()));
		map.put("destination", stompDestination);
		var mapConfig = new MapConfiguration(map);
		configureDestination(mapConfig);
		destination.initialize();

		try (var subscriber = createSubscriber(stompDestination, 1)) {

			var receivedMessage = new AtomicReference<String>();

			var message = createMessage(
				"test-event-id",
				"LOGIN",
				"application/json",
				"{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8)
			);

			// act

			destination.send(message);

			// assert

			await().atMost(Duration.ofMinutes(5)).pollInterval(Duration.ofSeconds(2)).until(() -> {
				try {
					var received = subscriber.takeMessage(1, TimeUnit.SECONDS);
					if (received != null) {
						receivedMessage.set(received);
						return true;
					}
					return false;
				} catch (Exception e) {
					return false;
				}
			});

			assertThat(receivedMessage.get()).isNotNull();
			assertThat(receivedMessage.get()).isEqualTo("{\"type\":\"LOGIN\"}");
		}
	}

	@Test
	public void shouldSend_Tls() throws Exception {

		// arrange

		var tls = TlsMaterial.builder()
			.withEnabled(true)
			.withTrustStorePassword("changeit")
			.withKeyStorePassword("changeit")
			.withKeyPassword("changeit")
			.withServerHostNames(new String[] { "localhost", "127.0.0.1", "host.docker.internal", "kubernetes.docker.internal" })
			.build();

		startWithServerOnlyTLS(tls);
		var stompDestination = "/queue/test-events";
		var map = new HashMap<String, Object>();
		map.put("host", "127.0.0.1");
		map.put("port", String.valueOf(getStompsPort()));
		map.put("destination", stompDestination);
		map.put("tls.enabled", true);
		map.put("tls.trust-store.loader.kind", "jks-file-path");
		map.put("tls.trust-store.loader.path", tls.getTrustStoreFilePath());
		map.put("tls.trust-store.password", tls.getTrustStorePassword());
		var mapConfig = new MapConfiguration(map);
		configureDestination(mapConfig);
		destination.initialize();

		try (var subscriber = createTlsSubscriber(stompDestination, tls)) {

			var receivedMessage = new AtomicReference<String>();

			var message = createMessage(
				"test-event-id",
				"LOGIN",
				"application/json",
				"{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8)
			);

			// act

			destination.send(message);

			// assert

			await().atMost(Duration.ofMinutes(5)).pollInterval(Duration.ofSeconds(2)).until(() -> {
				try {
					var received = subscriber.takeMessage(1, TimeUnit.SECONDS);
					if (received != null) {
						receivedMessage.set(received);
						return true;
					}
					return false;
				} catch (Exception e) {
					return false;
				}
			});

			assertThat(receivedMessage.get()).isNotNull();
			assertThat(receivedMessage.get()).isEqualTo("{\"type\":\"LOGIN\"}");
		}
	}

	@Test
	public void shouldSend_mTls() throws Exception {

		// arrange

		var tls = TlsMaterial.builder()
			.withEnabled(true)
			.withTrustStorePassword("changeit")
			.withKeyStorePassword("changeit")
			.withKeyPassword("changeit")
			.withServerHostNames(new String[] { "localhost", "127.0.0.1", "host.docker.internal", "kubernetes.docker.internal" })
			.build();

		startWithClientAndServerTLS(tls);
		var stompDestination = "/queue/test-events";
		var map = new HashMap<String, Object>();
		map.put("host", "127.0.0.1");
		map.put("port", String.valueOf(getStompsPort()));
		map.put("destination", stompDestination);
		map.put("tls.enabled", true);
		map.put("tls.trust-store.loader.kind", "jks-file-base64");
		map.put("tls.trust-store.loader.base64", tls.getTrustStoreBase64());
		map.put("tls.trust-store.password", tls.getTrustStorePassword());
		map.put("tls.key-store.loader.kind", "jks-file-base64");
		map.put("tls.key-store.loader.base64", tls.getKeyStoreBase64());
		map.put("tls.key-store.password", tls.getKeyStorePassword());
		map.put("tls.key-store.key-password", tls.getKeyPassword());
		var mapConfig = new MapConfiguration(map);
		configureDestination(mapConfig);
		destination.initialize();

		try (var subscriber = createTlsSubscriber(stompDestination, tls)) {

			var receivedMessage = new AtomicReference<String>();

			var message = createMessage(
				"test-event-id",
				"LOGIN",
				"application/json",
				"{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8)
			);

			// act

			destination.send(message);

			// assert

			await().atMost(Duration.ofMinutes(5)).pollInterval(Duration.ofSeconds(2)).until(() -> {
				try {
					var received = subscriber.takeMessage(1, TimeUnit.SECONDS);
					if (received != null) {
						receivedMessage.set(received);
						return true;
					}
					return false;
				} catch (Exception e) {
					return false;
				}
			});

			assertThat(receivedMessage.get()).isNotNull();
			assertThat(receivedMessage.get()).isEqualTo("{\"type\":\"LOGIN\"}");
		}
	}

	// a consumer that names no version speaks STOMP 1.0, so the lines of its frame show the headers as the broker understood them

	@Test
	public void shouldDeliverEveryCharacterOfAHeader() throws Exception {

		// arrange

		startArtemis();
		var stompDestination = "test-events";
		var map = new HashMap<String, Object>();
		map.put("host", "127.0.0.1");
		map.put("port", String.valueOf(getStompPort()));
		map.put("username", USERNAME);
		map.put("password", PASSWORD);
		map.put("destination", stompDestination);
		map.put("headers.X-Path", "C:\\new\\data");
		map.put("headers.X-User", "DOMAIN\\bob");
		map.put("headers.X-Url", "https://api.example:8443/events?a=b");
		map.put("headers.X-Escaped-Url", "https\\c//api.example");
		map.put("headers.X-Escaped-User", "DOMAIN\\\\charlie");
		configureDestination(new MapConfiguration(map));
		destination.initialize();

		var consumer = new StompConnection();
		consumer.open("127.0.0.1", getStompPort());

		try {

			consumer.connect(USERNAME, PASSWORD);
			consumer.subscribe(stompDestination);

			// act

			destination.send(createMessage("test-event-id", "LOGIN", "application/json", "{}".getBytes(StandardCharsets.UTF_8)));

			// assert

			assertThat(consumer.receiveFrame(30_000).lines())
				.contains("X-Path:C:\\new\\data")
				.contains("X-User:DOMAIN\\bob")
				.contains("X-Url:https://api.example:8443/events?a=b")
				.contains("X-Escaped-Url:https://api.example")
				.contains("X-Escaped-User:DOMAIN\\charlie");
		} finally {
			consumer.close();
		}
	}
}
