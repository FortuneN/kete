package io.github.fortunen.kete.integrationtests.redisstreamdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.awaitility.Awaitility.await;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;

public class sendTests extends TestBase {

	@Test
	public void shouldSend_NonTls() throws Exception {

		// arrange

		startRedis();
		var map = new HashMap<String, Object>();
		map.put("host", getHost());
		map.put("port", getPort());
		map.put("stream", "test-stream");
		var mapConfig = new MapConfiguration(map);
		configureDestination(mapConfig);
		destination.initialize();

		var message = createMessage(
			"test-event-id",
			"test-realm",
			false,
			"LOGIN",
			"application/json",
			"{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8),
			null,
			null
		);

		// act

		destination.send(message);

		// assert

		await().atMost(Duration.ofMinutes(5)).pollInterval(Duration.ofSeconds(2)).until(() -> !readFromStream("test-stream").isEmpty());

		var messages = readFromStream("test-stream");
		assertThat(messages).hasSize(1);
		assertThat(messages.get(0).getBody().get("body")).isEqualTo("{\"type\":\"LOGIN\"}");
		assertThat(messages.get(0).getBody().get("eventtype")).isEqualTo("LOGIN");
		assertThat(messages.get(0).getBody().get("contenttype")).isEqualTo("application/json");
	}

	@Test
	public void shouldSendToEveryNodeRightAfterConnecting_Cluster() throws Exception {

		// arrange

		startRedisCluster();
		var map = new HashMap<String, Object>();
		map.put("mode", "cluster");
		map.put("cluster-nodes", getHost() + ":" + container.getMappedPort(REDIS_CLUSTER_PORTS[0]));
		map.put("stream", "events-${eventTypeLowerCase}");
		configureDestination(new MapConfiguration(map));
		destination.initialize();

		// act

		// every event type has its own stream, so the events are spread over all nodes

		for (var i = 0; i < 12; i++) {
			destination.send(createMessage("test-event-id-" + i, "test-realm", false, "TYPE" + i, "application/json", "{}".getBytes(StandardCharsets.UTF_8), null, null));
		}

		// assert

		var streams = 0;
		for (var port : REDIS_CLUSTER_PORTS) {
			var streamsOnNode = Integer.parseInt(redisCli(port, "dbsize"));
			assertThat(streamsOnNode).isPositive();
			streams += streamsOnNode;
		}
		assertThat(streams).isEqualTo(12);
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

		startWithServerOnlyTLS(tls);
		var map = new HashMap<String, Object>();
		map.put("host", getHost());
		map.put("port", getTlsPort());
		map.put("stream", "test-stream");
		map.put("tls.enabled", true);
		map.put("tls.trust-store.loader.kind", "jks-file-path");
		map.put("tls.trust-store.loader.path", tls.getTrustStoreFilePath());
		map.put("tls.trust-store.password", tls.getTrustStorePassword());
		var mapConfig = new MapConfiguration(map);
		configureDestination(mapConfig);
		destination.initialize();

		var message = createMessage(
			"test-event-id",
			"test-realm",
			false,
			"LOGIN",
			"application/json",
			"{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8),
			null,
			null
		);

		// act

		destination.send(message);

		// assert

		await().atMost(Duration.ofMinutes(5)).pollInterval(Duration.ofSeconds(2)).until(() -> !readFromStreamWithTls("test-stream", tls).isEmpty());

		var messages = readFromStreamWithTls("test-stream", tls);
		assertThat(messages).hasSize(1);
		assertThat(messages.get(0).getBody().get("body")).isEqualTo("{\"type\":\"LOGIN\"}");
		assertThat(messages.get(0).getBody().get("eventtype")).isEqualTo("LOGIN");
		assertThat(messages.get(0).getBody().get("contenttype")).isEqualTo("application/json");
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

		startWithServerOnlyTLS(tls);
		var map = new HashMap<String, Object>();
		map.put("host", getHost());
		map.put("port", getTlsPort());
		map.put("stream", "test-stream");
		map.put("tls.enabled", true);
		map.put("tls.trust-store.loader.kind", "jks-file-path");
		map.put("tls.trust-store.loader.path", tls.getTrustStoreFilePath());
		map.put("tls.trust-store.password", tls.getTrustStorePassword());
		var mapConfig = new MapConfiguration(map);
		configureDestination(mapConfig);
		destination.initialize();

		var message = createMessage(
			"test-event-id",
			"test-realm",
			false,
			"LOGIN",
			"application/json",
			"{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8),
			null,
			null
		);

		// act

		destination.send(message);

		// assert

		await().atMost(Duration.ofMinutes(5)).pollInterval(Duration.ofSeconds(2)).until(() -> !readFromStreamWithTls("test-stream", tls).isEmpty());

		var messages = readFromStreamWithTls("test-stream", tls);
		assertThat(messages).hasSize(1);
		assertThat(messages.get(0).getBody().get("body")).isEqualTo("{\"type\":\"LOGIN\"}");
		assertThat(messages.get(0).getBody().get("eventtype")).isEqualTo("LOGIN");
		assertThat(messages.get(0).getBody().get("contenttype")).isEqualTo("application/json");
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

		startWithServerOnlyTLS(tls);
		var map = new HashMap<String, Object>();
		map.put("host", getHost());
		map.put("port", getTlsPort());
		map.put("stream", "test-stream");
		map.put("tls.enabled", true);
		map.put("tls.verify-hostname", true);
		map.put("tls.trust-store.loader.kind", "jks-file-path");
		map.put("tls.trust-store.loader.path", tls.getTrustStoreFilePath());
		map.put("tls.trust-store.password", tls.getTrustStorePassword());
		var mapConfig = new MapConfiguration(map);
		configureDestination(mapConfig);

		var message = createMessage(
			"test-event-id",
			"test-realm",
			false,
			"LOGIN",
			"application/json",
			"{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8),
			null,
			null
		);

		// act

		var thrown = catchThrowable(() -> {
			destination.initialize();
			destination.send(message);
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

		startWithClientAndServerTLS(tls);
		var map = new HashMap<String, Object>();
		map.put("host", getHost());
		map.put("port", getTlsPort());
		map.put("stream", "test-stream");
		map.put("tls.enabled", true);
		map.put("tls.trust-store.loader.kind", "jks-file-base64");
		map.put("tls.trust-store.loader.base64", tls.getTrustStoreBase64());
		map.put("tls.trust-store.password", tls.getTrustStorePassword());
		map.put("tls.key-store.loader.kind", "jks-file-base64");
		map.put("tls.key-store.loader.base64", tls.getKeyStoreBase64());
		map.put("tls.key-store.password", tls.getKeyStorePassword());
		map.put("tls.key-password", tls.getKeyPassword());
		var mapConfig = new MapConfiguration(map);
		configureDestination(mapConfig);
		destination.initialize();

		var message = createMessage(
			"test-event-id",
			"test-realm",
			false,
			"LOGIN",
			"application/json",
			"{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8),
			null,
			null
		);

		// act

		destination.send(message);

		// assert

		await().atMost(Duration.ofMinutes(5)).pollInterval(Duration.ofSeconds(2)).until(() -> !readFromStreamWithTls("test-stream", tls).isEmpty());

		var messages = readFromStreamWithTls("test-stream", tls);
		assertThat(messages).hasSize(1);
		assertThat(messages.get(0).getBody().get("body")).isEqualTo("{\"type\":\"LOGIN\"}");
		assertThat(messages.get(0).getBody().get("eventtype")).isEqualTo("LOGIN");
		assertThat(messages.get(0).getBody().get("contenttype")).isEqualTo("application/json");
	}
}
