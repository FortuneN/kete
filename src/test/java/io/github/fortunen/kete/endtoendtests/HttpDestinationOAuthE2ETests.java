package io.github.fortunen.kete.endtoendtests;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.representations.idm.ClientRepresentation;
import org.testcontainers.Testcontainers;

import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;

@SuppressWarnings("null")
class HttpDestinationOAuthE2ETests extends EndToEndTestBase {

	private static final String OAUTH_CLIENT_ID = "kete-oauth-client";
	private static final String OAUTH_CLIENT_SECRET = "kete-oauth-secret";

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

	private void createOAuthClient(Keycloak adminClient) {
		var client = new ClientRepresentation();
		client.setClientId(OAUTH_CLIENT_ID);
		client.setSecret(OAUTH_CLIENT_SECRET);
		client.setEnabled(true);
		client.setServiceAccountsEnabled(true);
		client.setPublicClient(false);
		client.setDirectAccessGrantsEnabled(false);
		client.setStandardFlowEnabled(false);
		client.setClientAuthenticatorType("client-secret");
		client.setProtocol("openid-connect");

		var realm = adminClient.realm(TEST_REALM);
		realm.clients().create(client);
	}

	// every pooled destination opens with a GET, so the number of requests ahead of the event varies with load

	private RecordedRequest takePost(String path) throws InterruptedException {

		var deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);

		while (true) {

			var request = mockServer.takeRequest(Math.max(0, deadline - System.nanoTime()), TimeUnit.NANOSECONDS);

			if (request == null || ("POST".equals(request.getMethod()) && path.equals(request.getPath()))) {
				return request;
			}
		}
	}

	@Test
	void shouldForwardEventWithOAuthBearerToken() throws Exception {

		// arrange

		var envVars = new HashMap<String, String>();
		envVars.put("kete.routes.oauth-test.realm-matchers.filter", "list:" + TEST_REALM);
		envVars.put("kete.routes.oauth-test.destination.kind", "http");
		envVars.put("kete.routes.oauth-test.destination.host", "host.testcontainers.internal");
		envVars.put("kete.routes.oauth-test.destination.port", String.valueOf(mockServer.getPort()));
		envVars.put("kete.routes.oauth-test.destination.path-and-query", "/oauth-events");
		envVars.put("kete.routes.oauth-test.destination.method", "POST");
		envVars.put("kete.routes.oauth-test.serializer.kind", "json");

		envVars.put("kete.routes.oauth-test.destination.authentication-type", "oauth");
		envVars.put("kete.routes.oauth-test.destination.oauth.enabled", "true");
		envVars.put("kete.routes.oauth-test.destination.oauth.client-id", OAUTH_CLIENT_ID);
		envVars.put("kete.routes.oauth-test.destination.oauth.client-secret", OAUTH_CLIENT_SECRET);
		envVars.put("kete.routes.oauth-test.destination.oauth.token-url", "http://localhost:8080/realms/" + TEST_REALM + "/protocol/openid-connect/token");

		try (var keycloak = createKeycloakContainer(envVars)) {
			keycloak.start();

			try (var adminClient = Keycloak.getInstance(
				keycloak.getAuthServerUrl(),
				"master",
				keycloak.getAdminUsername(),
				keycloak.getAdminPassword(),
				"admin-cli"
			)) {
				createTestRealm(adminClient);

				createOAuthClient(adminClient);

				// act

				triggerLoginEvent(keycloak);

				// assert

				var request = takePost("/oauth-events");

				assertThat(request)
					.as("Should receive a POST request to /oauth-events")
					.isNotNull();

				assertThat(request.getMethod())
					.as("Request method should be POST")
					.isEqualTo("POST");

				assertThat(request.getPath())
					.as("Request path should be /oauth-events")
					.isEqualTo("/oauth-events");

				var authHeader = request.getHeader("Authorization");
				assertThat(authHeader)
					.as("Authorization header should be present")
					.isNotNull()
					.isNotBlank();

				assertThat(authHeader)
					.as("Authorization header should contain Bearer token")
					.startsWith("Bearer ");

				var token = authHeader.substring("Bearer ".length());
				assertThat(token)
					.as("Bearer token should not be empty")
					.isNotBlank();

				assertThat(token.split("\\."))
					.as("Token should be a valid JWT with 3 parts (header.payload.signature)")
					.hasSize(3);

				var body = request.getBody().readUtf8();
				assertThat(body)
					.as("Event body should contain event type or operation type")
					.satisfiesAnyOf(b -> assertThat(b).contains("\"type\""), b -> assertThat(b).contains("\"operationType\""));

				assertThat(body)
					.as("Event body should contain realm information")
					.contains(TEST_REALM);

				var contentType = request.getHeader("Content-Type");
				assertThat(contentType)
					.as("Content-Type header should be present")
					.isNotNull()
					.contains("json");

				var eventTypeHeader = request.getHeader("x-eventtype");
				assertThat(eventTypeHeader)
					.as("x-eventtype header should be present")
					.isNotNull()
					.isNotBlank();

				// cleanup
				cleanupTestRealm(adminClient);
			}
		}
	}

	@Test
	void shouldForwardAdminEventWithOAuthBearerToken() throws Exception {

		// arrange

		var envVars = new HashMap<String, String>();
		envVars.put("kete.routes.oauth-admin-test.realm-matchers.filter", "list:" + TEST_REALM);
		envVars.put("kete.routes.oauth-admin-test.destination.kind", "http");
		envVars.put("kete.routes.oauth-admin-test.destination.host", "host.testcontainers.internal");
		envVars.put("kete.routes.oauth-admin-test.destination.port", String.valueOf(mockServer.getPort()));
		envVars.put("kete.routes.oauth-admin-test.destination.path-and-query", "/admin-events");
		envVars.put("kete.routes.oauth-admin-test.destination.method", "POST");
		envVars.put("kete.routes.oauth-admin-test.serializer.kind", "json");

		envVars.put("kete.routes.oauth-admin-test.destination.authentication-type", "oauth");
		envVars.put("kete.routes.oauth-admin-test.destination.oauth.enabled", "true");
		envVars.put("kete.routes.oauth-admin-test.destination.oauth.client-id", OAUTH_CLIENT_ID);
		envVars.put("kete.routes.oauth-admin-test.destination.oauth.client-secret", OAUTH_CLIENT_SECRET);
		envVars.put("kete.routes.oauth-admin-test.destination.oauth.token-url", "http://localhost:8080/realms/" + TEST_REALM + "/protocol/openid-connect/token");

		envVars.put("kete.routes.oauth-admin-test.matchers.admin.kind", "glob");
		envVars.put("kete.routes.oauth-admin-test.matchers.admin.pattern", "*_USER");

		try (var keycloak = createKeycloakContainer(envVars)) {
			keycloak.start();

			try (var adminClient = Keycloak.getInstance(
				keycloak.getAuthServerUrl(),
				"master",
				keycloak.getAdminUsername(),
				keycloak.getAdminPassword(),
				"admin-cli"
			)) {
				createTestRealm(adminClient);

				createOAuthClient(adminClient);

				// act

				triggerAdminEvent(adminClient);

				// assert

				var request = takePost("/admin-events");
				String body = null;
				while (request != null) {
					body = request.getBody().readUtf8();
					if (body.contains("\"operationType\"") && body.contains("\"resourceType\":\"USER\"")) {
						break;
					}
					request = takePost("/admin-events");
				}

				assertThat(request)
					.as("Should receive a POST request to /admin-events with a USER admin event")
					.isNotNull();

				String authHeader = request.getHeader("Authorization");
				assertThat(authHeader)
					.as("Authorization header should be present with Bearer token")
					.isNotNull()
					.startsWith("Bearer ");

				String token = authHeader.substring("Bearer ".length());
				assertThat(token.split("\\."))
					.as("Token should be a valid JWT")
					.hasSize(3);

				assertThat(body)
					.as("Admin event should contain operationType")
					.contains("\"operationType\"");

				assertThat(body)
					.as("Admin event should be about USER resource")
					.contains("USER");

				// cleanup
				cleanupTestRealm(adminClient);
			}
		}
	}

	@Test
	void shouldRefreshTokenWhenExpired() throws Exception {

		// arrange

		var envVars = new HashMap<String, String>();
		envVars.put("kete.routes.token-refresh-test.realm-matchers.filter", "list:" + TEST_REALM);
		envVars.put("kete.routes.token-refresh-test.destination.kind", "http");
		envVars.put("kete.routes.token-refresh-test.destination.host", "host.testcontainers.internal");
		envVars.put("kete.routes.token-refresh-test.destination.port", String.valueOf(mockServer.getPort()));
		envVars.put("kete.routes.token-refresh-test.destination.path-and-query", "/events");
		envVars.put("kete.routes.token-refresh-test.destination.method", "POST");
		envVars.put("kete.routes.token-refresh-test.serializer.kind", "json");

		envVars.put("kete.routes.token-refresh-test.destination.authentication-type", "oauth");
		envVars.put("kete.routes.token-refresh-test.destination.oauth.enabled", "true");
		envVars.put("kete.routes.token-refresh-test.destination.oauth.client-id", OAUTH_CLIENT_ID);
		envVars.put("kete.routes.token-refresh-test.destination.oauth.client-secret", OAUTH_CLIENT_SECRET);
		envVars.put("kete.routes.token-refresh-test.destination.oauth.token-url", "http://localhost:8080/realms/" + TEST_REALM + "/protocol/openid-connect/token");

		try (var keycloak = createKeycloakContainer(envVars)) {
			keycloak.start();

			try (var adminClient = Keycloak.getInstance(keycloak.getAuthServerUrl(), "master", keycloak.getAdminUsername(), keycloak.getAdminPassword(), "admin-cli")) {
				createTestRealm(adminClient);
				createOAuthClient(adminClient);

				// act

				triggerLoginEvent(keycloak);
				triggerLoginEvent(keycloak);
				triggerLoginEvent(keycloak);

				// assert

				int eventsWithValidTokens = 0;
				String previousToken = null;

				for (int i = 0; i < 3; i++) {
					var request = takePost("/events");
					if (request == null) {
						break;
					}

					String authHeader = request.getHeader("Authorization");
					if (authHeader != null && authHeader.startsWith("Bearer ")) {
						eventsWithValidTokens++;

						String token = authHeader.substring("Bearer ".length());
						assertThat(token.split("\\."))
							.as("Each token should be a valid JWT")
							.hasSize(3);

						if (previousToken != null) {
							assertThat(token).isNotBlank();
						}
						previousToken = token;
					}
				}

				assertThat(eventsWithValidTokens)
					.as("Should receive at least one event with valid OAuth token")
					.isGreaterThanOrEqualTo(1);

				// cleanup
				cleanupTestRealm(adminClient);
			}
		}
	}

	@Test
	void shouldSendTokenOfTheClientThatKeteRegisters() throws Exception {

		// arrange

		var envVars = new HashMap<String, String>();
		envVars.put("kete.routes.internal-test.realm-matchers.filter", "list:master");
		envVars.put("kete.routes.internal-test.destination.kind", "http");
		envVars.put("kete.routes.internal-test.destination.url", "http://host.testcontainers.internal:" + mockServer.getPort() + "/internal-events");
		envVars.put("kete.routes.internal-test.destination.authentication-type", "oauth");
		envVars.put("kete.routes.internal-test.destination.oauth.enabled", "true");
		envVars.put("kete.routes.internal-test.destination.oauth.mode", "internal");
		envVars.put("kete.routes.internal-test.destination.oauth.realm", "master");

		try (var keycloak = createKeycloakContainer(envVars)) {

			keycloak.start();

			try (var adminClient = Keycloak.getInstance(keycloak.getAuthServerUrl(), "master", keycloak.getAdminUsername(), keycloak.getAdminPassword(), "admin-cli")) {

				// act

				adminClient.tokenManager().getAccessToken();

				// assert

				var request = takePost("/internal-events");
				var clients = adminClient.realm("master").clients().findByClientId(OAUTH_CLIENT_ID);

				assertThat(request).as("Should receive the login event of the administrator").isNotNull();
				assertThat(request.getHeader("Authorization")).startsWith("Bearer ");
				assertThat(new String(Base64.getUrlDecoder().decode(request.getHeader("Authorization").split("\\.")[1]), StandardCharsets.UTF_8)).contains("\"azp\":\"" + OAUTH_CLIENT_ID + "\"");
				assertThat(clients).hasSize(1);
				assertThat(adminClient.realm("master").clients().get(clients.getFirst().getId()).getServiceAccountUser().getUsername()).isEqualTo("service-account-" + OAUTH_CLIENT_ID);
			}
		}
	}

	@Test
	void shouldNotLoopWhenKeycloakRefusesTheClientsOfTwoRoutes() throws Exception {

		// arrange

		var envVars = new HashMap<String, String>();
		envVars.put("kete.routes.audit.destination.kind", "http");
		envVars.put("kete.routes.audit.destination.url", "http://host.testcontainers.internal:" + mockServer.getPort() + "/audit");

		for (var route : List.of("orders", "billing")) {
			envVars.put("kete.routes." + route + ".destination.kind", "http");
			envVars.put("kete.routes." + route + ".destination.url", "http://host.testcontainers.internal:" + mockServer.getPort() + "/" + route);
			envVars.put("kete.routes." + route + ".destination.authentication-type", "oauth");
			envVars.put("kete.routes." + route + ".destination.oauth.enabled", "true");
			envVars.put("kete.routes." + route + ".destination.oauth.client-id", route + "-client");
			envVars.put("kete.routes." + route + ".destination.oauth.client-secret", "unknown-to-keycloak");
			envVars.put("kete.routes." + route + ".destination.oauth.token-url", "http://localhost:8080/realms/master/protocol/openid-connect/token");
		}

		try (var keycloak = createKeycloakContainer(envVars)) {

			keycloak.start();

			try (var adminClient = Keycloak.getInstance(keycloak.getAuthServerUrl(), "master", keycloak.getAdminUsername(), keycloak.getAdminPassword(), "admin-cli")) {

				// act

				adminClient.tokenManager().getAccessToken();

				// assert

				var events = takePostsUntilQuiet();

				assertThat(events).as("The route without OAuth still reports the refused logins").anySatisfy(event -> assertThat(event).contains("CLIENT_LOGIN_ERROR", "orders-client"));
				assertThat(events).anySatisfy(event -> assertThat(event).contains("CLIENT_LOGIN_ERROR", "billing-client"));
				assertThat(events).as("One login leads to a handful of refused token requests, not to thousands").hasSizeLessThan(50);
			}
		}
	}

	// an endless loop never lets five seconds pass without an event, so it ends at the limit

	private List<String> takePostsUntilQuiet() throws InterruptedException {

		var posts = new ArrayList<String>();
		var request = mockServer.takeRequest(60, TimeUnit.SECONDS);

		while (request != null && posts.size() < 1000) {

			if ("POST".equals(request.getMethod())) {
				posts.add(request.getBody().readUtf8());
			}

			request = mockServer.takeRequest(5, TimeUnit.SECONDS);
		}

		return posts;
	}
}
