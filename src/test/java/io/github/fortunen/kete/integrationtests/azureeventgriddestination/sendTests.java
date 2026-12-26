package io.github.fortunen.kete.integrationtests.azureeventgriddestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.Timeout.ThreadMode;

import io.github.fortunen.kete.TlsMaterial;
import okhttp3.mockwebserver.MockResponse;

public class sendTests extends TestBase {

	@Test
	public void shouldSend_NonTls() throws Exception {

		// arrange - Event Grid SDK requires HTTPS, so use MockWebServer in HTTPS mode

		var tls = TlsMaterial.builder()
			.withEnabled(true)
			.withTrustStorePassword("changeit")
			.withKeyStorePassword("changeit")
			.withKeyPassword("changeit")
			.withServerHostNames(new String[] { "localhost", "127.0.0.1", "host.docker.internal", "kubernetes.docker.internal" })
			.build();

		startMockServerWithTls(tls);
		mockServer.enqueue(new MockResponse().setResponseCode(200)); // for initialize() test GET
		mockServer.enqueue(new MockResponse().setResponseCode(200)); // for send() POST
		configureDestinationWithTls(tls);
		destination.initialize();

		var message = createMessage(
			"test-event-id",
			"LOGIN",
			"application/json",
			"{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8)
		);

		// act

		destination.send(message);

		// assert

		mockServer.takeRequest(1, TimeUnit.MINUTES); // discard initialize() test GET
		var request = mockServer.takeRequest(1, TimeUnit.MINUTES);
		assertThat(request.getMethod()).isEqualTo("POST");
		assertThat(request.getBody().readUtf8()).contains("\"type\":\"LOGIN\"");
		assertThat(request.getHeader("aeg-sas-key")).isEqualTo(ACCESS_KEY);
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

		startMockServerWithTls(tls);
		mockServer.enqueue(new MockResponse().setResponseCode(200)); // for initialize() test GET
		mockServer.enqueue(new MockResponse().setResponseCode(200)); // for send() POST
		configureDestinationWithTls(tls);
		destination.initialize();

		var message = createMessage(
			"test-event-id",
			"LOGIN",
			"application/json",
			"{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8)
		);

		// act

		destination.send(message);

		// assert

		mockServer.takeRequest(1, TimeUnit.MINUTES); // discard initialize() test GET
		var request = mockServer.takeRequest(1, TimeUnit.MINUTES);
		assertThat(request.getMethod()).isEqualTo("POST");
		assertThat(request.getBody().readUtf8()).contains("\"type\":\"LOGIN\"");
		assertThat(request.getHeader("aeg-sas-key")).isEqualTo(ACCESS_KEY);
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

		startMockServerWithTls(tls);
		mockServer.enqueue(new MockResponse().setResponseCode(200)); // for initialize() test GET
		mockServer.enqueue(new MockResponse().setResponseCode(200)); // for send() POST
		configureDestinationWithMtls(tls);
		destination.initialize();

		var message = createMessage(
			"test-event-id",
			"LOGIN",
			"application/json",
			"{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8)
		);

		// act

		destination.send(message);

		// assert

		mockServer.takeRequest(1, TimeUnit.MINUTES); // discard initialize() test GET
		var request = mockServer.takeRequest(1, TimeUnit.MINUTES);
		assertThat(request.getMethod()).isEqualTo("POST");
		assertThat(request.getBody().readUtf8()).contains("\"type\":\"LOGIN\"");
		assertThat(request.getHeader("aeg-sas-key")).isEqualTo(ACCESS_KEY);
	}

	@Test
	@Timeout(value = 150, threadMode = ThreadMode.SEPARATE_THREAD)
	public void shouldGiveUpOnAServiceThatAcceptsTheEventAndNeverAnswers() throws Exception {

		// arrange

		var tls = TlsMaterial.builder()
			.withEnabled(true)
			.withTrustStorePassword("changeit")
			.withKeyStorePassword("changeit")
			.withKeyPassword("changeit")
			.withServerHostNames(new String[] { "localhost", "127.0.0.1", "host.docker.internal", "kubernetes.docker.internal" })
			.build();

		startMockServerWithTls(tls);
		answerOnlyTheStartUpCheck();
		configureDestinationWithTls(tls, Map.of("response-timeout-seconds", 1));
		destination.initialize();

		var message = createMessage("test-event-id", "LOGIN", "application/json", "{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8));

		// act

		var start = System.nanoTime();
		var thrown = catchThrowable(() -> destination.send(message));
		var seconds = Duration.ofNanos(System.nanoTime() - start).toSeconds();

		// assert

		assertThat(thrown).isNotNull();
		assertThat(seconds).as("The Azure SDK alone waits 60 seconds for each of its four attempts").isBetween(4L, 119L);
		assertThat(mockServer.getRequestCount()).as("The start-up check and four attempts").isEqualTo(5);
	}
}
