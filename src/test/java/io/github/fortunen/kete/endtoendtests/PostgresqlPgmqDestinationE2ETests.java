package io.github.fortunen.kete.endtoendtests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.HashMap;
import java.util.Locale;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.keycloak.admin.client.Keycloak;

import io.github.fortunen.kete.testutils.PostgresqlTestContainer;

class PostgresqlPgmqDestinationE2ETests extends EndToEndTestBase {

	private static final String QUEUE_TEMPLATE = "keycloak-events-${realmLowerCase}";
	private static final String QUEUE_RESOLVED = "keycloak-events-" + TEST_REALM.toLowerCase(Locale.ROOT);

	private PostgresqlTestContainer postgresql;

	@AfterEach
	void tearDown() {
		if (postgresql != null) {
			postgresql.stop();
		}
		cleanupNetwork();
	}

	@Test
	void shouldForwardLoginEventToPostgresqlPgmq() throws Exception {

		// arrange - Keycloak keeps its own data on the same server, so its PostgreSQL driver and the copy in KETE run side by side

		postgresql = new PostgresqlTestContainer(PostgresqlTestContainer.PGMQ_IMAGE, PostgresqlTestContainer.createQueueSql(QUEUE_RESOLVED) + "CREATE DATABASE keycloak;\n")
			.withNetwork(createNetwork())
			.withNetworkAliases("postgresql");
		postgresql.start();
		postgresql.awaitReady();

		var envVars = new HashMap<String, String>();
		envVars.put("KC_DB", "postgres");
		envVars.put("KC_DB_URL", "jdbc:postgresql://postgresql:" + PostgresqlTestContainer.PORT + "/keycloak");
		envVars.put("KC_DB_USERNAME", PostgresqlTestContainer.ADMIN_USERNAME);
		envVars.put("KC_DB_PASSWORD", PostgresqlTestContainer.ADMIN_PASSWORD);
		envVars.put("kete.routes.postgresql-test.realm-matchers.filter", "list:" + TEST_REALM);
		envVars.put("kete.routes.postgresql-test.destination.kind", "postgresql-pgmq");
		envVars.put("kete.routes.postgresql-test.destination.host", "postgresql");
		envVars.put("kete.routes.postgresql-test.destination.database", PostgresqlTestContainer.DATABASE);
		envVars.put("kete.routes.postgresql-test.destination.username", PostgresqlTestContainer.USERNAME);
		envVars.put("kete.routes.postgresql-test.destination.password", PostgresqlTestContainer.PASSWORD);
		envVars.put("kete.routes.postgresql-test.destination.queue", QUEUE_TEMPLATE);

		try (var keycloak = createKeycloakContainer(envVars)) {
			keycloak.start();

			try (var adminClient = Keycloak.getInstance(keycloak.getAuthServerUrl(), "master", keycloak.getAdminUsername(), keycloak.getAdminPassword(), "admin-cli")) {
				createTestRealm(adminClient);

				// act

				triggerLoginEvent(keycloak);

				// assert

				await().atMost(Duration.ofMinutes(5)).pollInterval(Duration.ofSeconds(2)).until(() -> postgresql.readQueue(QUEUE_RESOLVED).stream().anyMatch(row -> row.get(1).contains("\"eventtype\": \"LOGIN\"")));

				assertThat(postgresql.readQueue(QUEUE_RESOLVED)).allSatisfy(row -> {
					assertThat(row.get(0)).contains(TEST_REALM);
					assertThat(row.get(1)).contains("\"contenttype\": \"application/json\"");
					assertThat(row.get(2)).isEqualTo("object");
				});

				// cleanup

				cleanupTestRealm(adminClient);
			}
		}
	}
}
