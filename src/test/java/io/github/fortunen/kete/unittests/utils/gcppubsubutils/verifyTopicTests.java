package io.github.fortunen.kete.unittests.utils.gcppubsubutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.net.ConnectException;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.time.Duration;

import org.junit.jupiter.api.Test;

import com.google.api.client.http.HttpHeaders;
import com.google.api.client.http.HttpResponseException;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.testing.http.MockHttpTransport;
import com.google.api.services.pubsub.Pubsub;

import io.github.fortunen.kete.testutils.RecordingHttpServer;
import io.github.fortunen.kete.testutils.PortUtils;
import io.github.fortunen.kete.testutils.SilentServer;
import io.github.fortunen.kete.utils.GcpPubSubUtils;

public class verifyTopicTests {

	private static final Duration TIMEOUT = Duration.ofSeconds(10);

	private Pubsub createClient(String url, Duration timeout) {
		return GcpPubSubUtils.createClient(new NetHttpTransport(), url, GcpPubSubUtils.createRequestInitializer(null, timeout));
	}

	@Test
	public void shouldAskForTheTopic() throws Exception {

		// arrange

		try (var server = new RecordingHttpServer(200, "application/json", "{}")) {

			// act

			GcpPubSubUtils.verifyTopic(createClient(server.getUrl(), TIMEOUT), "projects/my-project/topics/keycloak");

			// assert

			assertThat(server.getRequests()).hasSize(1);
			assertThat(server.getRequests().getFirst().method()).isEqualTo("GET");
			assertThat(server.getRequests().getFirst().uri()).isEqualTo("/v1/projects/my-project/topics/keycloak");
		}
	}

	@Test
	public void shouldAcceptAMissingPermissionToRead() throws Exception {

		// arrange

		try (var server = new RecordingHttpServer(403, "application/json", "{\"error\":{\"code\":403,\"status\":\"PERMISSION_DENIED\"}}")) {

			// act & assert

			assertThatCode(() -> GcpPubSubUtils.verifyTopic(createClient(server.getUrl(), TIMEOUT), "projects/my-project/topics/keycloak")).doesNotThrowAnyException();
			assertThat(server.getRequests()).hasSize(1);
		}
	}

	@Test
	public void shouldThrowForEveryOtherError() throws Exception {

		for (var status : new int[] { 400, 401, 404, 429, 500, 503 }) {

			// arrange

			try (var server = new RecordingHttpServer(status, "text/html", "<html>refused</html>")) {

				// act

				var thrown = catchThrowable(() -> GcpPubSubUtils.verifyTopic(createClient(server.getUrl(), TIMEOUT), "projects/my-project/topics/keycloak"));

				// assert

				assertThat(thrown).isInstanceOfSatisfying(HttpResponseException.class, exception -> assertThat(exception.getStatusCode()).isEqualTo(status));
			}
		}
	}

	@Test
	public void shouldPassOnTheExceptionOfTheClientItself() {

		// arrange

		var failure = new HttpResponseException.Builder(404, "Not Found", new HttpHeaders()).build();
		var client = GcpPubSubUtils.createClient(new MockHttpTransport(), "https://pubsub.example", request -> {
			throw failure;
		});

		// act

		var thrown = catchThrowable(() -> GcpPubSubUtils.verifyTopic(client, "projects/my-project/topics/keycloak"));

		// assert

		assertThat(thrown).isSameAs(failure);
	}

	@Test
	public void shouldStopWaitingForAServerThatNeverAnswers() throws Exception {

		// arrange

		try (var server = new SilentServer()) {

			// act

			var thrown = catchThrowable(() -> GcpPubSubUtils.verifyTopic(createClient("http://" + server.getHost() + ":" + server.getPort(), Duration.ofMillis(300)), "projects/my-project/topics/keycloak"));

			// assert

			assertThat(thrown).isInstanceOf(SocketTimeoutException.class);
		}
	}

	@Test
	public void shouldThrowWhenNothingListens() {

		// arrange

		var url = "http://127.0.0.1:" + PortUtils.findFreePort();

		// act

		var thrown = catchThrowable(() -> GcpPubSubUtils.verifyTopic(createClient(url, TIMEOUT), "projects/my-project/topics/keycloak"));

		// assert

		assertThat(thrown).isInstanceOf(ConnectException.class);
	}

	@Test
	public void shouldThrowWhenTheServerHangsUp() throws Exception {

		// arrange

		try (var server = new RecordingHttpServer(RecordingHttpServer.NO_ANSWER, "", "")) {

			// act

			var thrown = catchThrowable(() -> GcpPubSubUtils.verifyTopic(createClient(server.getUrl(), TIMEOUT), "projects/my-project/topics/keycloak"));

			// assert

			assertThat(thrown).isInstanceOf(SocketException.class);
			assertThat(server.getRequests()).isNotEmpty();
		}
	}

	@Test
	public void shouldThrowWhenTheTopicIsNoPathOfATopic() {

		for (var topicPath : new String[] { "", "keycloak", "projects/my-project/topics/", "projects/my-project/topics/a/b" }) {

			// arrange

			var client = GcpPubSubUtils.createClient(new MockHttpTransport(), "https://pubsub.example", null);

			// act

			var thrown = catchThrowable(() -> GcpPubSubUtils.verifyTopic(client, topicPath));

			// assert

			assertThat(thrown).as(topicPath).isExactlyInstanceOf(IllegalArgumentException.class).hasMessageContaining("topic");
		}
	}

	@Test
	public void shouldThrowWhenTheTopicIsNull() {

		// arrange

		var client = GcpPubSubUtils.createClient(new MockHttpTransport(), "https://pubsub.example", null);

		// act

		var thrown = catchThrowable(() -> GcpPubSubUtils.verifyTopic(client, null));

		// assert

		assertThat(thrown).isExactlyInstanceOf(NullPointerException.class).hasMessageContaining("topic");
	}

	@Test
	public void shouldThrowWhenTheClientIsNull() {

		// act

		var thrown = catchThrowable(() -> GcpPubSubUtils.verifyTopic(null, "projects/my-project/topics/keycloak"));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("pubsub is required");
	}
}
