package io.github.fortunen.kete.endtoendtests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.keycloak.admin.client.Keycloak;
import org.postgresql.PGConnection;

import io.github.fortunen.kete.testutils.PostgresqlTestContainer;

class PostgresqlNotifyDestinationE2ETests extends EndToEndTestBase {

	private static final String CHANNEL_TEMPLATE = "keycloak-events-${realmLowerCase}";
	private static final String CHANNEL_RESOLVED = "keycloak-events-" + TEST_REALM.toLowerCase(Locale.ROOT);

	private PostgresqlTestContainer postgresql;

	@AfterEach
	void tearDown() {
		if (postgresql != null) {
			postgresql.stop();
		}
		cleanupNetwork();
	}

	@Test
	void shouldForwardLoginEventToPostgresqlNotify() throws Exception {

		// arrange

		postgresql = new PostgresqlTestContainer(PostgresqlTestContainer.IMAGE, "")
			.withNetwork(createNetwork())
			.withNetworkAliases("postgresql");
		postgresql.start();
		postgresql.awaitReady();

		var envVars = new HashMap<String, String>();
		envVars.put("kete.routes.postgresql-test.realm-matchers.filter", "list:" + TEST_REALM);
		envVars.put("kete.routes.postgresql-test.destination.kind", "postgresql-notify");
		envVars.put("kete.routes.postgresql-test.destination.host", "postgresql");
		envVars.put("kete.routes.postgresql-test.destination.database", PostgresqlTestContainer.DATABASE);
		envVars.put("kete.routes.postgresql-test.destination.username", PostgresqlTestContainer.USERNAME);
		envVars.put("kete.routes.postgresql-test.destination.password", PostgresqlTestContainer.PASSWORD);
		envVars.put("kete.routes.postgresql-test.destination.channel", CHANNEL_TEMPLATE);
		envVars.put("kete.routes.postgresql-test.serializer.kind", "yaml");

		try (var listener = postgresql.connect(); var keycloak = createKeycloakContainer(envVars)) {

			try (var statement = listener.createStatement()) {
				statement.execute("LISTEN \"" + CHANNEL_RESOLVED + "\"");
			}

			keycloak.start();

			try (var adminClient = Keycloak.getInstance(keycloak.getAuthServerUrl(), "master", keycloak.getAdminUsername(), keycloak.getAdminPassword(), "admin-cli")) {
				createTestRealm(adminClient);

				// act

				triggerLoginEvent(keycloak);

				// assert

				var payloads = new ArrayList<String>();

				await().atMost(Duration.ofMinutes(5)).pollInterval(Duration.ofSeconds(2)).until(() -> {
					for (var notification : listener.unwrap(PGConnection.class).getNotifications()) {
						payloads.add(notification.getParameter());
					}
					return payloads.stream().anyMatch(payload -> payload.contains("type: \"LOGIN\""));
				});

				assertThat(payloads).allSatisfy(payload -> assertThat(payload).contains(TEST_REALM));

				// cleanup

				cleanupTestRealm(adminClient);
			}
		}
	}
}
