package io.github.fortunen.kete.unittests.utils.gcppubsubutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.io.IOException;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.api.client.http.HttpResponseException;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.testing.http.MockHttpTransport;
import com.google.api.services.pubsub.Pubsub;
import com.google.api.services.pubsub.model.PubsubMessage;

import io.github.fortunen.kete.testutils.RecordingHttpServer;
import io.github.fortunen.kete.testutils.SilentServer;
import io.github.fortunen.kete.utils.GcpPubSubUtils;

public class publishTests {

	private static final Duration TIMEOUT = Duration.ofSeconds(10);
	private static final byte[] BODY = { (byte) 0xFB, (byte) 0xEF, (byte) 0xFF, 0 };
	private static final String TOPIC = "projects/my-project/topics/keycloak";
	private static final PubsubMessage MESSAGE = GcpPubSubUtils.createMessage(BODY, Map.of("eventtype", "LOGIN", "x-text", "\"a\"\r\n\u20AC"), "realm");

	private Pubsub createClient(String url, Duration timeout) {
		return GcpPubSubUtils.createClient(new NetHttpTransport(), url, GcpPubSubUtils.createRequestInitializer(null, timeout));
	}

	@Test
	public void shouldPostTheMessage() throws Exception {

		// arrange

		try (var server = new RecordingHttpServer(200, "application/json", "{\"messageIds\":[\"1\"]}")) {

			// act

			GcpPubSubUtils.publish(createClient(server.getUrl(), TIMEOUT), TOPIC, MESSAGE);

			// assert

			assertThat(server.getRequests()).hasSize(1);

			var request = server.getRequests().getFirst();

			assertThat(request.method()).isEqualTo("POST");
			assertThat(request.uri()).isEqualTo("/v1/projects/my-project/topics/keycloak:publish");
			assertThat(request.header("Content-Type")).startsWith("application/json");
		}
	}

	@Test
	public void shouldPutOneMessageWithEverythingIntoTheRequest() throws Exception {

		// arrange

		var initializer = GcpPubSubUtils.createRequestInitializer(null, TIMEOUT);

		try (var server = new RecordingHttpServer(200, "application/json", "{\"messageIds\":[\"1\"]}")) {

			var client = GcpPubSubUtils.createClient(new NetHttpTransport(), server.getUrl(), request -> {
				initializer.initialize(request);
				request.setInterceptor(anyRequest -> anyRequest.setEncoding(null)); // the client compresses otherwise
			});

			// act

			GcpPubSubUtils.publish(client, TOPIC, MESSAGE);

			// assert

			var messages = new ObjectMapper().readTree(server.getRequests().getFirst().body()).get("messages");

			assertThat(messages).hasSize(1);
			assertThat(messages.get(0).propertyStream()).hasSize(3);
			assertThat(Base64.getUrlDecoder().decode(messages.get(0).get("data").asText())).isEqualTo(BODY);
			assertThat(messages.get(0).get("orderingKey").asText()).isEqualTo("realm");
			assertThat(messages.get(0).get("attributes").toString()).isEqualTo(new ObjectMapper().valueToTree(MESSAGE.getAttributes()).toString());
		}
	}

	@Test
	public void shouldAcceptSeveralMessageIds() throws Exception {

		// arrange

		try (var server = new RecordingHttpServer(200, "application/json", "{\"messageIds\":[\"1\",\"2\"]}")) {

			// act & assert

			assertThatCode(() -> GcpPubSubUtils.publish(createClient(server.getUrl(), TIMEOUT), TOPIC, MESSAGE)).doesNotThrowAnyException();
		}
	}

	@Test
	public void shouldThrowWhenTheAnswerNamesNoMessage() throws Exception {

		for (var answer : new String[] { "{}", "{\"messageIds\":[]}", "{\"messageIds\":null}", "{\"status\":\"ok\"}" }) {

			// arrange

			try (var server = new RecordingHttpServer(200, "application/json", answer)) {

				// act

				var thrown = catchThrowable(() -> GcpPubSubUtils.publish(createClient(server.getUrl(), TIMEOUT), TOPIC, MESSAGE));

				// assert

				assertThat(thrown).as(answer).isExactlyInstanceOf(IOException.class).hasMessage("GCP Pub/Sub publish failed: no message IDs returned");
			}
		}
	}

	@Test
	public void shouldThrowWhenTheAnswerIsNoJson() throws Exception {

		// arrange

		try (var server = new RecordingHttpServer(200, "text/html", "<html>Log in to the network</html>")) {

			// act

			var thrown = catchThrowable(() -> GcpPubSubUtils.publish(createClient(server.getUrl(), TIMEOUT), TOPIC, MESSAGE));

			// assert

			assertThat(thrown).isInstanceOfAny(IOException.class, IllegalArgumentException.class);
		}
	}

	@Test
	public void shouldThrowForEveryErrorEvenAMissingPermission() throws Exception {

		for (var status : new int[] { 400, 401, 403, 404, 429, 500, 503 }) {

			// arrange

			try (var server = new RecordingHttpServer(status, "application/json", "{\"error\":{\"code\":" + status + "}}")) {

				// act

				var thrown = catchThrowable(() -> GcpPubSubUtils.publish(createClient(server.getUrl(), TIMEOUT), TOPIC, MESSAGE));

				// assert

				assertThat(thrown).isInstanceOfSatisfying(HttpResponseException.class, exception -> assertThat(exception.getStatusCode()).isEqualTo(status));
			}
		}
	}

	@Test
	public void shouldStopWaitingForAServerThatNeverAnswers() throws Exception {

		// arrange

		try (var server = new SilentServer()) {

			// act

			var thrown = catchThrowable(() -> GcpPubSubUtils.publish(createClient("http://" + server.getHost() + ":" + server.getPort(), Duration.ofMillis(300)), TOPIC, MESSAGE));

			// assert

			assertThat(thrown).isInstanceOf(SocketTimeoutException.class);
		}
	}

	@Test
	public void shouldThrowWhenTheServerHangsUp() throws Exception {

		// arrange

		try (var server = new RecordingHttpServer(RecordingHttpServer.NO_ANSWER, "", "")) {

			// act

			var thrown = catchThrowable(() -> GcpPubSubUtils.publish(createClient(server.getUrl(), TIMEOUT), TOPIC, MESSAGE));

			// assert

			assertThat(thrown).isInstanceOf(SocketException.class);
		}
	}

	@Test
	public void shouldThrowWhenAParameterIsNull() {

		// arrange

		var client = GcpPubSubUtils.createClient(new MockHttpTransport(), "https://pubsub.example", null);

		// act

		var withoutClient = catchThrowable(() -> GcpPubSubUtils.publish(null, TOPIC, MESSAGE));
		var withoutMessage = catchThrowable(() -> GcpPubSubUtils.publish(client, TOPIC, null));
		var withoutTopic = catchThrowable(() -> GcpPubSubUtils.publish(client, null, MESSAGE));

		// assert

		assertThat(withoutClient).isExactlyInstanceOf(IllegalStateException.class).hasMessage("pubsub is required");
		assertThat(withoutMessage).isExactlyInstanceOf(IllegalStateException.class).hasMessage("message is required");
		assertThat(withoutTopic).isExactlyInstanceOf(NullPointerException.class).hasMessageContaining("topic");
	}

	// the client then returns null instead of an answer

	@Test
	public void shouldThrowWhenThereIsNoContent() throws Exception {

		// arrange

		try (var server = new RecordingHttpServer(204, "application/json", "")) {

			// act

			var thrown = catchThrowable(() -> GcpPubSubUtils.publish(createClient(server.getUrl(), TIMEOUT), TOPIC, MESSAGE));

			// assert

			assertThat(thrown).isExactlyInstanceOf(IOException.class).hasMessage("GCP Pub/Sub publish failed: no message IDs returned");
		}
	}
}
