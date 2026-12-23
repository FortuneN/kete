package io.github.fortunen.kete.endtoendtests;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.dataformat.csv.CsvMapper;
import com.fasterxml.jackson.dataformat.csv.CsvSchema;
import io.github.fortunen.kete.utils.JsonUtils;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import javax.xml.parsers.DocumentBuilderFactory;
import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.keycloak.admin.client.Keycloak;
import org.testcontainers.Testcontainers;

@SuppressWarnings("null")
class SerializersE2ETests extends EndToEndTestBase {

	private MockWebServer mockServer;

	@BeforeEach
	void setUp() throws Exception {
		mockServer = new MockWebServer();
		mockServer.setDispatcher(new Dispatcher() {
			@Override
			public MockResponse dispatch(RecordedRequest request) {
				return new MockResponse().setResponseCode(200);
			}
		});
		mockServer.start();
		Testcontainers.exposeHostPorts(mockServer.getPort());
	}

	@AfterEach
	void tearDown() throws Exception {
		if (mockServer != null) {
			mockServer.shutdown();
		}
		cleanupNetwork();
	}

	@Test
	void shouldForwardLoginEventAsCsv() throws Exception {

		// arrange

		try (var keycloak = createKeycloakContainer(createEnvVars("csv", "LOGIN"))) {
			keycloak.start();

			try (var adminClient = Keycloak.getInstance(keycloak.getAuthServerUrl(), "master", keycloak.getAdminUsername(), keycloak.getAdminPassword(), "admin-cli")) {
				createTestRealm(adminClient);

				// act

				triggerLoginEvent(keycloak);

				// assert

				try (var rows = new CsvMapper().readerForMapOf(String.class).with(CsvSchema.emptySchema().withHeader()).<Map<String, String>>readValues(takeEvent())) {
					var row = rows.next();
					assertThat(row.get("type")).isEqualTo("LOGIN");
					assertThat(JsonUtils.parseJson(row.get("details")).get("username").asText()).isEqualTo(TEST_USER);
				}

				// cleanup
				cleanupTestRealm(adminClient);
			}
		}
	}

	@Test
	void shouldForwardLoginErrorAsXmlWhenUsernameHasAControlCharacter() throws Exception {

		// arrange

		try (var keycloak = createKeycloakContainer(createEnvVars("xml", "LOGIN_ERROR"))) {
			keycloak.start();

			try (var adminClient = Keycloak.getInstance(keycloak.getAuthServerUrl(), "master", keycloak.getAdminUsername(), keycloak.getAdminPassword(), "admin-cli")) {
				createTestRealm(adminClient);

				// act

				var request = HttpRequest.newBuilder(URI.create(keycloak.getAuthServerUrl() + "/realms/" + TEST_REALM + "/protocol/openid-connect/token"))
					.header("Content-Type", "application/x-www-form-urlencoded")
					.POST(HttpRequest.BodyPublishers.ofString("grant_type=password&client_id=admin-cli&username=no%01body&password=wrong"))
					.build();

				// Keycloak answers 401 or, in newer versions, 400, and emits the event either way

				var response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
				assertThat(response.statusCode()).isBetween(400, 401);

				// assert

				var document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new ByteArrayInputStream(takeEvent()));
				assertThat(document.getElementsByTagName("type").item(0).getTextContent()).isEqualTo("LOGIN_ERROR");
				assertThat(document.getElementsByTagName("username").item(0).getTextContent()).isEqualTo("no\uFFFDbody");

				// cleanup
				cleanupTestRealm(adminClient);
			}
		}
	}

	private Map<String, String> createEnvVars(String serializer, String eventType) {

		var envVars = new HashMap<String, String>();
		envVars.put("kete.routes.serializer-test.realm-matchers.filter", "list:" + TEST_REALM);
		envVars.put("kete.routes.serializer-test.event-matchers.filter", "list:" + eventType);
		envVars.put("kete.routes.serializer-test.destination.kind", "http");
		envVars.put("kete.routes.serializer-test.destination.host", "host.testcontainers.internal");
		envVars.put("kete.routes.serializer-test.destination.port", String.valueOf(mockServer.getPort()));
		envVars.put("kete.routes.serializer-test.destination.path-and-query", "/events");
		envVars.put("kete.routes.serializer-test.destination.method", "POST");
		envVars.put("kete.routes.serializer-test.serializer.kind", serializer);

		return envVars;
	}

	// every pooled destination opens with a GET, so the number of requests ahead of the event varies with load

	private byte[] takeEvent() throws Exception {

		var request = mockServer.takeRequest(60, TimeUnit.SECONDS);

		while (request != null && !"POST".equals(request.getMethod())) {
			request = mockServer.takeRequest(60, TimeUnit.SECONDS);
		}

		assertThat(request).isNotNull();

		return request.getBody().readByteArray();
	}
}
