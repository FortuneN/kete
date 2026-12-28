package io.github.fortunen.kete.unittests.utils.sqlserverutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.Map;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.utils.SqlserverUtils;

public class createConnectionMaterialTests {

	private static TlsMaterial tlsDisabled() {
		return TlsMaterial.builder().build();
	}

	private static SqlserverUtils.Settings settings(String database, String password, int commandTimeoutSeconds, int connectionTimeoutSeconds) {
		return new SqlserverUtils.Settings("db.example", 14330, database, "user", password, "my-client", commandTimeoutSeconds, connectionTimeoutSeconds);
	}

	@Test
	public void shouldBuildTheProperties() {

		// act

		var material = SqlserverUtils.createConnectionMaterial(settings("events", "secret", 7, 3), tlsDisabled());

		// assert

		assertThat(material.trustManager()).isNull();
		assertThat(material.verifyHostname()).isFalse();
		assertThat(material.properties()).containsExactlyInAnyOrderEntriesOf(Map.ofEntries(
			Map.entry("user", "user"),
			Map.entry("encrypt", "false"),
			Map.entry("password", "secret"),
			Map.entry("loginTimeout", "3"),
			Map.entry("portNumber", "14330"),
			Map.entry("connectRetryCount", "0"),
			Map.entry("socketTimeout", "12000"),
			Map.entry("databaseName", "events"),
			Map.entry("serverName", "db.example"),
			Map.entry("applicationName", "my-client"),
			Map.entry("socketFactoryClass", SqlserverUtils.TrackingSocketFactory.class.getName())
		));
	}

	@Test
	public void shouldLeaveOutABlankPassword() {

		// act

		var material = SqlserverUtils.createConnectionMaterial(settings("events", "", 7, 3), tlsDisabled());

		// assert

		assertThat(material.properties()).doesNotContainKey("password").containsEntry("user", "user");
	}

	@Test
	public void shouldNotLimitTheCommandTimeWhenItIsZero() {

		// act

		var material = SqlserverUtils.createConnectionMaterial(settings("events", "secret", 0, 0), tlsDisabled());

		// assert

		assertThat(material.properties()).containsEntry("socketTimeout", "0").containsEntry("loginTimeout", "0");
	}

	@Test
	public void shouldKeepSpecialCharactersOutOfTheConnectionString() {

		// act

		var material = SqlserverUtils.createConnectionMaterial(settings("a b;encrypt=false}\u00FC", "se;cr=et}", 7, 3), tlsDisabled());

		// assert

		assertThat(material.properties()).containsEntry("databaseName", "a b;encrypt=false}\u00FC").containsEntry("password", "se;cr=et}").containsEntry("encrypt", "false");
	}

	@Test
	public void shouldUseTheConfiguredCertificatesWhenTlsIsEnabled() {

		// arrange

		var tls = TlsMaterial.builder().withEnabled(true).withVersion("TLSv1.2").build();

		// act

		var material = SqlserverUtils.createConnectionMaterial(settings("events", "secret", 7, 3), tls);

		// assert

		assertThat(material.trustManager()).isSameAs(tls.getTrustManagerFactory().getTrustManagers()[0]);
		assertThat(material.verifyHostname()).isFalse();
		assertThat(material.properties())
			.containsEntry("encrypt", "true")
			.containsEntry("sslProtocol", "TLSv1.2")
			.containsEntry("trustManagerClass", SqlserverUtils.ServerTrustManager.class.getName());
	}

	@Test
	public void shouldVerifyTheHostnameWhenConfigured() {

		// arrange

		var tls = TlsMaterial.builder().withConfiguration(new MapConfiguration(Map.of("enabled", true, "verify-hostname", true))).build();

		// act

		var material = SqlserverUtils.createConnectionMaterial(settings("events", "secret", 7, 3), tls);

		// assert

		assertThat(material.verifyHostname()).isTrue();
	}

	@Test
	public void shouldThrowWhenSettingsNull() {

		// act

		var thrown = catchThrowable(() -> SqlserverUtils.createConnectionMaterial(null, tlsDisabled()));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("settings is required");
	}

	@Test
	public void shouldThrowWhenTlsNull() {

		// act

		var thrown = catchThrowable(() -> SqlserverUtils.createConnectionMaterial(settings("events", "secret", 7, 3), null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("tls is required");
	}

	@Test
	public void shouldRejectIncompleteSettings() {

		// act

		var host = catchThrowable(() -> new SqlserverUtils.Settings(" ", 1433, "events", "user", "", "kete", 1, 1));
		var database = catchThrowable(() -> new SqlserverUtils.Settings("h", 1433, "", "user", "", "kete", 1, 1));
		var username = catchThrowable(() -> new SqlserverUtils.Settings("h", 1433, "events", "", "", "kete", 1, 1));
		var password = catchThrowable(() -> new SqlserverUtils.Settings("h", 1433, "events", "user", null, "kete", 1, 1));
		var clientName = catchThrowable(() -> new SqlserverUtils.Settings("h", 1433, "events", "user", "", null, 1, 1));
		var commandTimeout = catchThrowable(() -> new SqlserverUtils.Settings("h", 1433, "events", "user", "", "kete", -1, 1));
		var connectionTimeout = catchThrowable(() -> new SqlserverUtils.Settings("h", 1433, "events", "user", "", "kete", 1, -1));

		// assert

		assertThat(host).isInstanceOf(IllegalStateException.class).hasMessage("host is required");
		assertThat(database).isInstanceOf(IllegalStateException.class).hasMessage("database is required");
		assertThat(username).isInstanceOf(IllegalStateException.class).hasMessage("username is required");
		assertThat(password).isInstanceOf(IllegalStateException.class).hasMessage("password is required");
		assertThat(clientName).isInstanceOf(IllegalStateException.class).hasMessage("clientName is required");
		assertThat(commandTimeout).isInstanceOf(IllegalStateException.class).hasMessage("commandTimeoutSeconds must be non-negative");
		assertThat(connectionTimeout).isInstanceOf(IllegalStateException.class).hasMessage("connectionTimeoutSeconds must be non-negative");
	}

	@Test
	public void shouldUseTheLongestTimesOfTheDriverForLongerOnes() {

		for (var seconds : new int[] { 65535, 65536, Integer.MAX_VALUE }) {

			// act

			var material = SqlserverUtils.createConnectionMaterial(settings("events", "secret", 7, seconds), tlsDisabled());

			// assert

			assertThat(material.properties()).as(String.valueOf(seconds)).containsEntry("loginTimeout", "65535");
		}

		for (var seconds : new int[] { 2_147_479, Integer.MAX_VALUE }) {

			// act

			var material = SqlserverUtils.createConnectionMaterial(settings("events", "secret", seconds, 3), tlsDisabled());

			// assert

			assertThat(material.properties()).as(String.valueOf(seconds)).containsEntry("socketTimeout", "2147483647");
		}
	}
}
