package io.github.fortunen.kete.unittests.utils.gcpcloudtasksutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.google.cloud.tasks.v2.CreateTaskRequest;
import com.google.cloud.tasks.v2.HttpMethod;
import com.google.protobuf.TextFormat;

import io.github.fortunen.kete.utils.GcpCloudTasksUtils;

public class createTaskRequestTests {

	private static final byte[] PAYLOAD = "LOGIN".getBytes(StandardCharsets.UTF_8);
	private static final String QUEUE = "projects/my-project/locations/europe-west1/queues/keycloak";

	@Test
	public void shouldAskForATaskThatSendsTheEvent() throws Exception {

		// arrange

		var expected = """
			parent: "projects/my-project/locations/europe-west1/queues/keycloak"
			task {
			  http_request {
			    url: "https://events.example/hook?a=b"
			    http_method: PUT
			    headers { key: "eventtype" value: "LOGIN" }
			    body: "LOGIN"
			  }
			}
			""";

		// act

		var result = GcpCloudTasksUtils.createTaskRequest(QUEUE, "PUT", "https://events.example/hook?a=b", Map.of("eventtype", "LOGIN"), PAYLOAD);

		// assert - nothing else is set: Google names the task and starts it at once

		assertThat(result).isEqualTo(TextFormat.parse(expected, CreateTaskRequest.class));
	}

	@Test
	public void shouldKnowEveryMethodThatMayHaveABody() {

		for (var httpMethod : new String[] { "POST", "PUT", "PATCH" }) {

			// act

			var result = GcpCloudTasksUtils.createTaskRequest(QUEUE, httpMethod, "https://events.example", Map.of(), PAYLOAD);

			// assert

			assertThat(result.getTask().getHttpRequest().getHttpMethod()).isEqualTo(HttpMethod.valueOf(httpMethod));
			assertThat(result.getTask().getHttpRequest().getHttpMethod().name()).isEqualTo(httpMethod);
		}
	}

	@Test
	public void shouldNotChangeHostileHeaders() {

		// arrange

		var headers = Map.of("x-text", "\"a\" 'b'\r\n\u20AC \uD83D\uDE00 ${realm}", "x-empty", "");

		// act

		var result = GcpCloudTasksUtils.createTaskRequest(QUEUE, "POST", "https://events.example", headers, PAYLOAD);

		// assert

		assertThat(result.getTask().getHttpRequest().getHeadersMap()).isEqualTo(headers);
	}

	@Test
	public void shouldNotChangeBinaryOrEmptyBodies() {

		for (var payload : new byte[][] { { 0, (byte) 0xFF, (byte) 0xC3, 0x28 }, {} }) {

			// act

			var result = GcpCloudTasksUtils.createTaskRequest(QUEUE, "POST", "https://events.example", Map.of(), payload);

			// assert

			assertThat(result.getTask().getHttpRequest().getBody().toByteArray()).isEqualTo(payload);
		}
	}

	@Test
	public void shouldNotFollowLaterChangesOfThePayloadAndTheHeaders() {

		// arrange

		var payload = PAYLOAD.clone();
		var headers = new HashMap<>(Map.of("eventtype", "LOGIN"));

		// act

		var result = GcpCloudTasksUtils.createTaskRequest(QUEUE, "POST", "https://events.example", headers, payload);

		payload[0] = 'X';
		headers.put("eventtype", "LOGOUT");

		// assert

		assertThat(result.getTask().getHttpRequest().getBody().toStringUtf8()).isEqualTo("LOGIN");
		assertThat(result.getTask().getHttpRequest().getHeadersMap()).isEqualTo(Map.of("eventtype", "LOGIN"));
	}

	@Test
	public void shouldThrowForAnUnknownMethod() {

		for (var httpMethod : new String[] { "TRACE", "post", "" }) {

			// act

			var thrown = catchThrowable(() -> GcpCloudTasksUtils.createTaskRequest(QUEUE, httpMethod, "https://events.example", Map.of(), PAYLOAD));

			// assert

			assertThat(thrown).as(httpMethod).isExactlyInstanceOf(IllegalArgumentException.class);
		}
	}

	@Test
	public void shouldThrowWhenAParameterIsNull() {

		// arrange

		var url = "https://events.example";

		// act & assert

		assertThat(catchThrowable(() -> GcpCloudTasksUtils.createTaskRequest(null, "POST", url, Map.of(), PAYLOAD))).isExactlyInstanceOf(NullPointerException.class);
		assertThat(catchThrowable(() -> GcpCloudTasksUtils.createTaskRequest(QUEUE, null, url, Map.of(), PAYLOAD))).isExactlyInstanceOf(NullPointerException.class);
		assertThat(catchThrowable(() -> GcpCloudTasksUtils.createTaskRequest(QUEUE, "POST", null, Map.of(), PAYLOAD))).isExactlyInstanceOf(NullPointerException.class);
		assertThat(catchThrowable(() -> GcpCloudTasksUtils.createTaskRequest(QUEUE, "POST", url, null, PAYLOAD))).isExactlyInstanceOf(NullPointerException.class);
		assertThat(catchThrowable(() -> GcpCloudTasksUtils.createTaskRequest(QUEUE, "POST", url, Map.of(), null))).isExactlyInstanceOf(NullPointerException.class);
	}
}
