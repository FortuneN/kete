package io.github.fortunen.kete.testutils;

import static org.awaitility.Awaitility.await;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import org.postgresql.Driver;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.utility.DockerImageName;

import com.github.dockerjava.api.model.ExposedPort;
import com.github.dockerjava.api.model.PortBinding;
import com.github.dockerjava.api.model.Ports;

import io.github.fortunen.kete.TlsMaterial;

// KETE logs in as "kete", a role that owns nothing: a test that needs more rights than the documentation names would fail

public class PostgresqlTestContainer extends GenericContainer<PostgresqlTestContainer> {

	public static final int PORT = 5432;
	public static final String USERNAME = "kete";
	public static final String DATABASE = "postgres";
	public static final String PASSWORD = "kete-password";
	public static final String ADMIN_USERNAME = "postgres";
	public static final String ADMIN_PASSWORD = "admin-password";
	public static final String IMAGE = "postgres:17-alpine";
	public static final String PGMQ_IMAGE = "ghcr.io/pgmq/pg18-pgmq:v1.13.2";

	public PostgresqlTestContainer(String image, String setupSql) {

		super(DockerImageName.parse(image));

		withExposedPorts(PORT);
		withEnv("POSTGRES_PASSWORD", ADMIN_PASSWORD);
		withCopyToContainer(Transferable.of("CREATE ROLE " + USERNAME + " LOGIN PASSWORD '" + PASSWORD + "';\n" + setupSql), "/docker-entrypoint-initdb.d/setup.sql");
	}

	public static String createQueueSql(String queue) {
		return "CREATE EXTENSION pgmq;\n"
			+ "SELECT pgmq.create('" + queue + "');\n"
			+ "GRANT USAGE ON SCHEMA pgmq TO " + USERNAME + ";\n"
			+ "GRANT INSERT, SELECT (msg_id) ON pgmq.\"q_" + queue + "\" TO " + USERNAME + ";\n";
	}

	public PostgresqlTestContainer withFixedHostPort(int hostPort) {
		return withCreateContainerCmdModifier(cmd -> cmd.getHostConfig().withPortBindings(new PortBinding(Ports.Binding.bindPort(hostPort), new ExposedPort(PORT))));
	}

	// KETE's role can only connect through TLS, so an event that arrives was sent through it; the tests read as the administrator, without TLS

	public PostgresqlTestContainer withTls(TlsMaterial tls, boolean requireClientCertificate) {

		var accessRules = "local all all trust\n"
			+ "host all " + ADMIN_USERNAME + " all scram-sha-256\n"
			+ "hostssl all " + USERNAME + " all scram-sha-256" + (requireClientCertificate ? " clientcert=verify-ca" : "") + "\n";

		// PostgreSQL refuses a private key that others can read

		var command = "cp /certs/server.key /tmp/server.key && chown postgres /tmp/server.key && chmod 600 /tmp/server.key && exec docker-entrypoint.sh postgres"
			+ " -c ssl=on -c ssl_cert_file=/certs/server.crt -c ssl_key_file=/tmp/server.key -c ssl_ca_file=/certs/ca.crt -c hba_file=/certs/pg_hba.conf";

		return withCopyToContainer(Transferable.of(accessRules, 0644), "/certs/pg_hba.conf")
			.withCopyToContainer(Transferable.of(tls.getCaCertificatePemBytes(), 0644), "/certs/ca.crt")
			.withCopyToContainer(Transferable.of(tls.getServerPrivateKeyPemBytes(), 0644), "/certs/server.key")
			.withCopyToContainer(Transferable.of(tls.getServerCertificatePemBytes(), 0644), "/certs/server.crt")
			.withCreateContainerCmdModifier(cmd -> cmd.withEntrypoint("sh", "-c", command));
	}

	public Connection connect() throws SQLException {

		var properties = new Properties();

		properties.setProperty("connectTimeout", "5");
		properties.setProperty("user", ADMIN_USERNAME);
		properties.setProperty("password", ADMIN_PASSWORD);

		return new Driver().connect("jdbc:postgresql://127.0.0.1:" + getMappedPort(PORT) + "/" + DATABASE, properties);
	}

	public void awaitReady() {
		await().atMost(Duration.ofMinutes(5)).pollInterval(Duration.ofSeconds(1)).until(() -> {
			try (var connection = connect()) {
				return connection.isValid(5);
			} catch (SQLException exception) {
				return false;
			}
		});
	}

	// one row per message: body, headers and the JSON type of the body

	public List<List<String>> readQueue(String queue) throws SQLException {

		try (var connection = connect(); var statement = connection.prepareStatement("SELECT message, headers, jsonb_typeof(message) FROM pgmq.read(?, 0, 100)")) {

			statement.setString(1, queue);

			var rows = new ArrayList<List<String>>();
			var result = statement.executeQuery();

			while (result.next()) {
				rows.add(List.of(result.getString(1), result.getString(2), result.getString(3)));
			}

			return rows;
		}
	}
}
