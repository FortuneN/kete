package io.github.fortunen.kete.testutils;

import static org.awaitility.Awaitility.await;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import org.testcontainers.containers.GenericContainer;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.utility.DockerImageName;

import com.github.dockerjava.api.model.ExposedPort;
import com.github.dockerjava.api.model.PortBinding;
import com.github.dockerjava.api.model.Ports;
import com.microsoft.sqlserver.jdbc.SQLServerDriver;

import io.github.fortunen.kete.TlsMaterial;
import lombok.SneakyThrows;

// KETE logs in as "kete", a user that owns nothing: a test that needs more rights than the documentation names would fail

public class SqlserverTestContainer extends GenericContainer<SqlserverTestContainer> {

	public static final int PORT = 1433;
	public static final String USERNAME = "kete";
	public static final String DATABASE = "events";
	public static final String FROM_SERVICE = "keycloak";
	public static final String PASSWORD = "Event-writer1";
	public static final String ADMIN_USERNAME = "sa";
	public static final String ADMIN_PASSWORD = "Admin-password1";
	public static final String IMAGE = "mcr.microsoft.com/mssql/server:2022-CU28-GDR1-ubuntu-22.04";
	public static final String END_DIALOG = "http://schemas.microsoft.com/SQL/ServiceBroker/EndDialog";

	public SqlserverTestContainer() {

		super(DockerImageName.parse(IMAGE));

		withEnv("ACCEPT_EULA", "Y");
		withExposedPorts(PORT);
		withEnv("MSSQL_SA_PASSWORD", ADMIN_PASSWORD);
	}

	public static String createServiceSql(String service) {
		return "CREATE QUEUE [" + service + "];\n"
			+ "CREATE SERVICE [" + service + "] ON QUEUE [" + service + "] ([DEFAULT]);\n"
			+ "GRANT SEND ON SERVICE::[" + service + "] TO " + USERNAME + ";\n";
	}

	public SqlserverTestContainer withFixedHostPort(int hostPort) {
		return withCreateContainerCmdModifier(cmd -> cmd.getHostConfig().withPortBindings(new PortBinding(Ports.Binding.bindPort(hostPort), new ExposedPort(PORT))));
	}

	// the server only accepts encrypted connections, and KETE only connects when it trusts the certificate, so an event that arrives was sent through TLS

	public SqlserverTestContainer withTls(TlsMaterial tls) {

		var settings = "[network]\nforceencryption = 1\ntlscert = /certs/server.crt\ntlskey = /certs/server.key\ntlsprotocols = 1.2\n";

		return withCopyToContainer(Transferable.of(settings, 0644), "/var/opt/mssql/mssql.conf")
			.withCopyToContainer(Transferable.of(tls.getServerPrivateKeyPemBytes(), 0644), "/certs/server.key")
			.withCopyToContainer(Transferable.of(tls.getServerCertificatePemBytes(), 0644), "/certs/server.crt");
	}

	private Connection connect(String database) throws SQLException {

		var properties = new Properties();

		properties.setProperty("loginTimeout", "5");
		properties.setProperty("databaseName", database);
		properties.setProperty("user", ADMIN_USERNAME);
		properties.setProperty("password", ADMIN_PASSWORD);
		properties.setProperty("trustServerCertificate", "true");

		return new SQLServerDriver().connect("jdbc:sqlserver://127.0.0.1:" + getMappedPort(PORT), properties);
	}

	public void awaitReady() {
		await().atMost(Duration.ofMinutes(5)).pollInterval(Duration.ofSeconds(1)).until(() -> {
			try (var connection = connect("master")) {
				return connection.isValid(5);
			} catch (SQLException exception) {
				return false;
			}
		});
	}

	public void execute(String database, String sql) throws SQLException {
		try (var connection = connect(database); var statement = connection.createStatement()) {
			statement.execute(sql);
		}
	}

	public void createServices(String... services) throws SQLException {

		execute("master", "CREATE DATABASE " + DATABASE);
		execute("master", "CREATE LOGIN " + USERNAME + " WITH PASSWORD = '" + PASSWORD + "', DEFAULT_DATABASE = " + DATABASE);
		execute(DATABASE, "CREATE USER " + USERNAME + " FOR LOGIN " + USERNAME);
		execute(DATABASE, "CREATE QUEUE [" + FROM_SERVICE + "];\nCREATE SERVICE [" + FROM_SERVICE + "] ON QUEUE [" + FROM_SERVICE + "];\nGRANT RECEIVE ON [" + FROM_SERVICE + "] TO " + USERNAME);

		for (var service : services) {
			execute(DATABASE, createServiceSql(service));
		}
	}

	@SneakyThrows
	public void failNextMessage(String queue) {
		execute(DATABASE, "DECLARE @conversation uniqueidentifier;\n"
			+ "WAITFOR (RECEIVE TOP (1) @conversation = conversation_handle FROM [" + queue + "]), TIMEOUT 30000;\n"
			+ "END CONVERSATION @conversation WITH ERROR = 1 DESCRIPTION = 'failed';");
	}

	public int count(String database, String table) throws SQLException {
		try (var connection = connect(database); var statement = connection.createStatement(); var result = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
			result.next();
			return result.getInt(1);
		}
	}

	// one row per message: message type and body

	public List<List<String>> readQueue(String queue) throws SQLException {

		try (var connection = connect(DATABASE); var statement = connection.createStatement()) {

			var rows = new ArrayList<List<String>>();
			var result = statement.executeQuery("SELECT message_type_name, ISNULL(message_body, 0x) FROM [" + queue + "] ORDER BY queuing_order");

			while (result.next()) {
				rows.add(List.of(result.getString(1), new String(result.getBytes(2), StandardCharsets.UTF_8)));
			}

			return rows;
		}
	}
}
