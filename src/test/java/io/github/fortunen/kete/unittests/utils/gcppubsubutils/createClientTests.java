package io.github.fortunen.kete.unittests.utils.gcppubsubutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.ArrayList;

import org.junit.jupiter.api.Test;

import com.google.api.client.http.HttpRequest;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.testing.http.MockHttpTransport;

import io.github.fortunen.kete.testutils.RecordingHttpServer;
import io.github.fortunen.kete.utils.GcpPubSubUtils;

public class createClientTests {

	@Test
	public void shouldTalkToTheUrl() {

		// arrange

		var transport = new MockHttpTransport();

		// act

		var result = GcpPubSubUtils.createClient(transport, "https://pubsub.googleapis.com", null);

		// assert

		assertThat(result.getBaseUrl()).isEqualTo("https://pubsub.googleapis.com/");
		assertThat(result.getApplicationName()).isEqualTo("kete");
		assertThat(result.getRequestFactory().getTransport()).isSameAs(transport);
	}

	@Test
	public void shouldKeepThePathOfTheUrl() throws Exception {

		// arrange

		try (var server = new RecordingHttpServer(200, "application/json", "{}")) {

			var client = GcpPubSubUtils.createClient(new NetHttpTransport(), server.getUrl() + "/gateway/pubsub", null);

			// act

			client.projects().topics().get("projects/p/topics/t").execute();

			// assert

			assertThat(server.getRequests()).hasSize(1);
			assertThat(server.getRequests().getFirst().method()).isEqualTo("GET");
			assertThat(server.getRequests().getFirst().uri()).isEqualTo("/gateway/pubsub/v1/projects/p/topics/t");
			assertThat(server.getRequests().getFirst().header("User-Agent")).startsWith("kete ");
		}
	}

	@Test
	public void shouldPassEveryRequestThroughTheInitializer() throws Exception {

		// arrange

		var requests = new ArrayList<HttpRequest>();
		var client = GcpPubSubUtils.createClient(new MockHttpTransport(), "https://pubsub.example", requests::add);

		// act

		client.projects().topics().get("projects/p/topics/t").buildHttpRequest();
		client.projects().topics().list("projects/p").buildHttpRequest();

		// assert

		assertThat(requests).extracting(request -> request.getUrl().build()).containsExactly("https://pubsub.example/v1/projects/p/topics/t", "https://pubsub.example/v1/projects/p/topics");
	}

	@Test
	public void shouldThrowWhenTheTransportIsNull() {

		// act

		var thrown = catchThrowable(() -> GcpPubSubUtils.createClient(null, "https://pubsub.example", null));

		// assert

		assertThat(thrown).isExactlyInstanceOf(NullPointerException.class);
	}
}
