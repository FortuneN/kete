package io.github.fortunen.kete.unittests.utils.postgresqlutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Map;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocketFactory;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.utils.PostgresqlUtils;

public class createConnectionMaterialTests {

	private static TlsMaterial tlsDisabled() {
		return TlsMaterial.builder().build();
	}

	private static PostgresqlUtils.Settings settings(String database, String password, int commandTimeoutSeconds, int connectionTimeoutSeconds) {
		return new PostgresqlUtils.Settings("db.example", 6432, database, "user", password, "my-client", commandTimeoutSeconds, connectionTimeoutSeconds);
	}

	@Test
	public void shouldBuildUrlAndProperties() {

		// act

		var material = PostgresqlUtils.createConnectionMaterial(settings("events", "secret", 7, 3), tlsDisabled());

		// assert

		assertThat(material.url()).isEqualTo("jdbc:postgresql://db.example:6432/events");
		assertThat(material.socketFactory()).isNull();
		assertThat(material.properties()).containsExactlyInAnyOrderEntriesOf(Map.of(
			"user", "user",
			"password", "secret",
			"sslmode", "disable",
			"loginTimeout", "3",
			"connectTimeout", "3",
			"socketTimeout", "12",
			"tcpKeepAlive", "true",
			"prepareThreshold", "0",
			"ApplicationName", "my-client"
		));
	}

	@Test
	public void shouldLeaveOutABlankPassword() {

		// act

		var material = PostgresqlUtils.createConnectionMaterial(settings("events", "", 7, 3), tlsDisabled());

		// assert

		assertThat(material.properties()).doesNotContainKey("password").containsEntry("user", "user");
	}

	@Test
	public void shouldNotLimitTheCommandTimeWhenItIsZero() {

		// act

		var material = PostgresqlUtils.createConnectionMaterial(settings("events", "secret", 0, 0), tlsDisabled());

		// assert

		assertThat(material.properties()).containsEntry("socketTimeout", "0").containsEntry("loginTimeout", "0").containsEntry("connectTimeout", "0");
	}

	@Test
	public void shouldNotLetTheDatabaseNameChangeTheConnection() {

		// act

		var material = PostgresqlUtils.createConnectionMaterial(settings("a b/c?sslmode=allow&\u00FC", "secret", 7, 3), tlsDisabled());

		// assert

		assertThat(material.url()).isEqualTo("jdbc:postgresql://db.example:6432/a+b%2Fc%3Fsslmode%3Dallow%26%C3%BC");
	}

	@Test
	public void shouldUseTheConfiguredCertificatesWhenTlsIsEnabled() {

		// arrange

		var tls = mock(TlsMaterial.class);
		var sslContext = mock(SSLContext.class);
		var socketFactory = mock(SSLSocketFactory.class);
		when(tls.isEnabled()).thenReturn(true);
		when(tls.getKeyStoreAndTrustStoreSSLContext()).thenReturn(sslContext);
		when(sslContext.getSocketFactory()).thenReturn(socketFactory);

		// act

		var material = PostgresqlUtils.createConnectionMaterial(settings("events", "secret", 7, 3), tls);

		// assert

		assertThat(material.socketFactory()).isSameAs(socketFactory);
		assertThat(material.properties()).containsEntry("sslmode", "require").containsEntry("sslfactory", PostgresqlUtils.TlsSocketFactory.class.getName());
	}

	@Test
	public void shouldVerifyTheHostnameWhenConfigured() {

		// arrange

		var tls = mock(TlsMaterial.class);
		var socketFactory = mock(SSLSocketFactory.class);
		when(tls.isEnabled()).thenReturn(true);
		when(tls.isVerifyHostname()).thenReturn(true);
		when(tls.getHostnameVerifyingSocketFactory()).thenReturn(socketFactory);

		// act

		var material = PostgresqlUtils.createConnectionMaterial(settings("events", "secret", 7, 3), tls);

		// assert

		assertThat(material.socketFactory()).isSameAs(socketFactory);
	}

	@Test
	public void shouldThrowWhenSettingsNull() {

		// act

		var thrown = catchThrowable(() -> PostgresqlUtils.createConnectionMaterial(null, tlsDisabled()));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("settings is required");
	}

	@Test
	public void shouldThrowWhenTlsNull() {

		// act

		var thrown = catchThrowable(() -> PostgresqlUtils.createConnectionMaterial(settings("events", "secret", 7, 3), null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("tls is required");
	}

	@Test
	public void shouldRejectIncompleteSettings() {

		// act

		var host = catchThrowable(() -> new PostgresqlUtils.Settings(" ", 5432, "events", "user", "", "kete", 1, 1));
		var database = catchThrowable(() -> new PostgresqlUtils.Settings("h", 5432, "", "user", "", "kete", 1, 1));
		var username = catchThrowable(() -> new PostgresqlUtils.Settings("h", 5432, "events", "", "", "kete", 1, 1));
		var password = catchThrowable(() -> new PostgresqlUtils.Settings("h", 5432, "events", "user", null, "kete", 1, 1));
		var clientName = catchThrowable(() -> new PostgresqlUtils.Settings("h", 5432, "events", "user", "", null, 1, 1));
		var commandTimeout = catchThrowable(() -> new PostgresqlUtils.Settings("h", 5432, "events", "user", "", "kete", -1, 1));
		var connectionTimeout = catchThrowable(() -> new PostgresqlUtils.Settings("h", 5432, "events", "user", "", "kete", 1, -1));

		// assert

		assertThat(host).isInstanceOf(IllegalStateException.class).hasMessage("host is required");
		assertThat(database).isInstanceOf(IllegalStateException.class).hasMessage("database is required");
		assertThat(username).isInstanceOf(IllegalStateException.class).hasMessage("username is required");
		assertThat(password).isInstanceOf(IllegalStateException.class).hasMessage("password is required");
		assertThat(clientName).isInstanceOf(IllegalStateException.class).hasMessage("clientName is required");
		assertThat(commandTimeout).isInstanceOf(IllegalStateException.class).hasMessage("commandTimeoutSeconds must be non-negative");
		assertThat(connectionTimeout).isInstanceOf(IllegalStateException.class).hasMessage("connectionTimeoutSeconds must be non-negative");
	}

	// the driver counts in int milliseconds

	@Test
	public void shouldNotOverflowWithTheLongestCommandTime() {

		for (var commandTimeoutSeconds : new int[] { 2_147_478, 2_147_479, Integer.MAX_VALUE }) {

			// act

			var material = PostgresqlUtils.createConnectionMaterial(settings("events", "secret", commandTimeoutSeconds, 3), tlsDisabled());

			// assert

			assertThat(material.properties()).as(String.valueOf(commandTimeoutSeconds)).containsEntry("socketTimeout", "2147483");
		}
	}
}
