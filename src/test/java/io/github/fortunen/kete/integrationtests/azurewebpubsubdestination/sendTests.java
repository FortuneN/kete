package io.github.fortunen.kete.integrationtests.azurewebpubsubdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout.ThreadMode;
import org.junit.jupiter.api.Timeout;

import io.github.fortunen.kete.TlsMaterial;
import okhttp3.mockwebserver.MockResponse;

public class sendTests extends TestBase {

	@Test
	public void shouldSend_NonTls() throws Exception {

		// arrange

		startMockServer();
		mockServer.enqueue(new MockResponse().setResponseCode(200)); // connection test response
		mockServer.enqueue(new MockResponse().setResponseCode(202)); // sendToAll response
		configureDestination();
		destination.initialize();

		var message = createMessage(
			"test-event-id", "LOGIN", "application/json",
			"{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8)
		);

		// act

		destination.send(message);

		// assert - verify the REST API request sent to MockWebServer

		mockServer.takeRequest(1, TimeUnit.MINUTES); // skip connection test GET
		var request = mockServer.takeRequest(1, TimeUnit.MINUTES);
		assertThat(request.getMethod()).isEqualTo("POST");
		assertThat(request.getPath()).contains("/api/hubs/" + HUB_NAME);
		assertThat(request.getBody().readUtf8()).isEqualTo("{\"type\":\"LOGIN\"}");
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
		mockServer.enqueue(new MockResponse().setResponseCode(200)); // connection test response
		mockServer.enqueue(new MockResponse().setResponseCode(202)); // sendToAll response
		configureDestinationWithTls(tls);
		destination.initialize();

		var message = createMessage(
			"test-event-id", "LOGIN", "application/json",
			"{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8)
		);

		// act

		destination.send(message);

		// assert

		mockServer.takeRequest(1, TimeUnit.MINUTES); // skip connection test GET
		var request = mockServer.takeRequest(1, TimeUnit.MINUTES);
		assertThat(request.getMethod()).isEqualTo("POST");
		assertThat(request.getPath()).contains("/api/hubs/" + HUB_NAME);
		assertThat(request.getBody().readUtf8()).isEqualTo("{\"type\":\"LOGIN\"}");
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

		startMockServerWithMtls(tls);
		mockServer.enqueue(new MockResponse().setResponseCode(200)); // connection test response
		mockServer.enqueue(new MockResponse().setResponseCode(202)); // sendToAll response
		configureDestinationWithMtls(tls);
		destination.initialize();

		var message = createMessage(
			"test-event-id", "LOGIN", "application/json",
			"{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8)
		);

		// act

		destination.send(message);

		// assert

		mockServer.takeRequest(1, TimeUnit.MINUTES); // skip connection test GET
		var request = mockServer.takeRequest(1, TimeUnit.MINUTES);
		assertThat(request.getMethod()).isEqualTo("POST");
		assertThat(request.getPath()).contains("/api/hubs/" + HUB_NAME);
		assertThat(request.getBody().readUtf8()).isEqualTo("{\"type\":\"LOGIN\"}");
	}

	@Test
	@Timeout(value = 150, threadMode = ThreadMode.SEPARATE_THREAD)
	public void shouldGiveUpOnAServiceThatAcceptsTheEventAndNeverAnswers() throws Exception {

		// arrange

		startMockServer();
		answerOnlyTheStartUpCheck();
		configureDestination(Map.of("response-timeout-seconds", 1));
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

	@Test
	public void shouldSend_PortOfItsOwnInTheConnectionString() throws Exception {

		// arrange

		startMockServer();
		mockServer.enqueue(new MockResponse().setResponseCode(200));
		mockServer.enqueue(new MockResponse().setResponseCode(202));
		configureDestination(Map.of("connection-string", "Endpoint=http://" + mockServer.getHostName() + ";Port=" + mockServer.getPort() + ";AccessKey=" + ACCESS_KEY + ";Version=1.0;"));
		destination.initialize();

		// act

		destination.send(createMessage("test-event-id", "LOGIN", "application/json", "{}".getBytes(StandardCharsets.UTF_8)));

		// assert

		mockServer.takeRequest(1, TimeUnit.MINUTES);
		assertThat(mockServer.takeRequest(1, TimeUnit.MINUTES).getPath()).contains("/api/hubs/" + HUB_NAME);
	}
}
