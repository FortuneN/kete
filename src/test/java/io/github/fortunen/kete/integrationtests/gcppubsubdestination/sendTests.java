package io.github.fortunen.kete.integrationtests.gcppubsubdestination;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;

public class sendTests extends TestBase {

	@Test
	public void shouldSend_NonTls() throws Exception {

		// arrange

		startEmulator();
		createTopicAndSubscription();
		configureDestination();
		destination.initialize();

		var message = createMessage(
			"test-event-id", "LOGIN", "application/json",
			"{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8)
		);

		// act

		destination.send(message);

		// assert - pull from the subscription to verify the message was published

		var messages = pullMessages();
		assertThat(messages).hasSize(1);
		assertThat(messages.getFirst()).isEqualTo("{\"type\":\"LOGIN\"}");
	}

	@Test
	public void shouldSend_Tls() throws Exception {

		// arrange

		var tls = TlsMaterial.builder()
			.withEnabled(true)
			.withTrustStorePassword("changeit").withKeyStorePassword("changeit").withKeyPassword("changeit")
			.withServerHostNames(new String[] { "localhost", "127.0.0.1", "host.docker.internal", "kubernetes.docker.internal" })
			.build();

		startEmulatorOnNetwork();
		startNginxTlsProxy(tls, false);
		createTopicAndSubscription();
		configureDestinationWithTls(tls);
		destination.initialize();

		var message = createMessage(
			"test-event-id", "LOGIN", "application/json",
			"{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8)
		);

		// act

		destination.send(message);

		// assert - pull from the subscription (via plain HTTP to emulator) to verify

		var messages = pullMessages();
		assertThat(messages).hasSize(1);
		assertThat(messages.getFirst()).isEqualTo("{\"type\":\"LOGIN\"}");
	}

	@Test
	public void shouldSend_mTls() throws Exception {

		// arrange

		var tls = TlsMaterial.builder()
			.withEnabled(true)
			.withTrustStorePassword("changeit").withKeyStorePassword("changeit").withKeyPassword("changeit")
			.withServerHostNames(new String[] { "localhost", "127.0.0.1", "host.docker.internal", "kubernetes.docker.internal" })
			.build();

		startEmulatorOnNetwork();
		startNginxTlsProxy(tls, true);
		createTopicAndSubscription();
		configureDestinationWithMtls(tls);
		destination.initialize();

		var message = createMessage(
			"test-event-id", "LOGIN", "application/json",
			"{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8)
		);

		// act

		destination.send(message);

		// assert - pull from the subscription (via plain HTTP to emulator) to verify

		var messages = pullMessages();
		assertThat(messages).hasSize(1);
		assertThat(messages.getFirst()).isEqualTo("{\"type\":\"LOGIN\"}");
	}

	@Test
	public void shouldSend_UrlWithASlashAtTheEnd() throws Exception {

		// arrange

		startEmulator();
		createTopicAndSubscription();
		configureDestination(Map.of("url", getEmulatorBaseUrl() + "/"));
		destination.initialize();

		var message = createMessage(
			"test-event-id", "LOGIN", "application/json",
			"{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8)
		);

		// act

		destination.send(message);

		// assert

		assertThat(pullMessages()).containsExactly("{\"type\":\"LOGIN\"}");
	}
}
