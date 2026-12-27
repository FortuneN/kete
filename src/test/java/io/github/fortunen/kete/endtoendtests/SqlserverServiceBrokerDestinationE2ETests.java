package io.github.fortunen.kete.endtoendtests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.HashMap;
import java.util.Locale;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.keycloak.admin.client.Keycloak;

import io.github.fortunen.kete.testutils.SqlserverTestContainer;

class SqlserverServiceBrokerDestinationE2ETests extends EndToEndTestBase {

	private static final String SERVICE_TEMPLATE = "keycloak-events-${realmLowerCase}";
	private static final String SERVICE_RESOLVED = "keycloak-events-" + TEST_REALM.toLowerCase(Locale.ROOT);

	private SqlserverTestContainer sqlserver;

	@AfterEach
	void tearDown() {
		if (sqlserver != null) {
			sqlserver.stop();
		}
		cleanupNetwork();
	}

	@Test
	void shouldForwardLoginEventToSqlserverServiceBroker() throws Exception {

		// arrange - Keycloak keeps its own data on the same server, so its SQL Server driver and the copy in KETE run side by side

		sqlserver = new SqlserverTestContainer()
			.withNetwork(createNetwork())
			.withNetworkAliases("sqlserver");
		sqlserver.start();
		sqlserver.awaitReady();
		sqlserver.createServices(SERVICE_RESOLVED);
		sqlserver.execute("master", "CREATE DATABASE keycloak; ALTER DATABASE keycloak SET READ_COMMITTED_SNAPSHOT ON");

		var envVars = new HashMap<String, String>();
		envVars.put("KC_DB", "mssql");
		envVars.put("KC_TRANSACTION_XA_ENABLED", "false");
		envVars.put("KC_DB_URL", "jdbc:sqlserver://sqlserver:" + SqlserverTestContainer.PORT + ";databaseName=keycloak;encrypt=false");
		envVars.put("KC_DB_USERNAME", SqlserverTestContainer.ADMIN_USERNAME);
		envVars.put("KC_DB_PASSWORD", SqlserverTestContainer.ADMIN_PASSWORD);
		envVars.put("kete.routes.sqlserver-test.realm-matchers.filter", "list:" + TEST_REALM);
		envVars.put("kete.routes.sqlserver-test.destination.kind", "sqlserver-service-broker");
		envVars.put("kete.routes.sqlserver-test.destination.host", "sqlserver");
		envVars.put("kete.routes.sqlserver-test.destination.database", SqlserverTestContainer.DATABASE);
		envVars.put("kete.routes.sqlserver-test.destination.username", SqlserverTestContainer.USERNAME);
		envVars.put("kete.routes.sqlserver-test.destination.password", SqlserverTestContainer.PASSWORD);
		envVars.put("kete.routes.sqlserver-test.destination.from-service", SqlserverTestContainer.FROM_SERVICE);
		envVars.put("kete.routes.sqlserver-test.destination.to-service", SERVICE_TEMPLATE);

		try (var keycloak = createKeycloakContainer(envVars)) {
			keycloak.start();

			try (var adminClient = Keycloak.getInstance(keycloak.getAuthServerUrl(), "master", keycloak.getAdminUsername(), keycloak.getAdminPassword(), "admin-cli")) {
				createTestRealm(adminClient);

				// act

				triggerLoginEvent(keycloak);

				// assert

				await().atMost(Duration.ofMinutes(5)).pollInterval(Duration.ofSeconds(2)).until(() -> sqlserver.readQueue(SERVICE_RESOLVED).stream().anyMatch(row -> row.get(1).contains("\"type\":\"LOGIN\"")));

				assertThat(sqlserver.readQueue(SERVICE_RESOLVED)).filteredOn(row -> !SqlserverTestContainer.END_DIALOG.equals(row.get(0))).allSatisfy(row -> {
					assertThat(row.get(0)).isEqualTo("DEFAULT");
					assertThat(row.get(1)).contains(TEST_REALM);
				});

				// cleanup

				cleanupTestRealm(adminClient);
			}
		}
	}
}
