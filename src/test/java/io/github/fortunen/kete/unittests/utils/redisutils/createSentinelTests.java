package io.github.fortunen.kete.unittests.utils.redisutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.utils.RedisUtils;
import io.lettuce.core.RedisURI;

public class createSentinelTests {

	private static RedisUtils.Settings withDatabase(int database, boolean hasDatabase) {
		return new RedisUtils.Settings(null, 6379, database, hasDatabase, null, null, "kete", 7, 3);
	}

	private static TlsMaterial tlsDisabled() {
		return TlsMaterial.builder().build();
	}

	@Test
	public void shouldUseTheStandardPortOfSentinelsForEveryNodeWithoutOne() {

		// act

		var material = RedisUtils.createSentinel(withDatabase(0, false), "mymaster", "s1.example, s2.example:1 ,s3.example,", tlsDisabled());

		// assert

		assertThat(material.redisUri().getSentinels()).extracting(RedisURI::getHost).containsExactly("s1.example", "s2.example", "s3.example");
		assertThat(material.redisUri().getSentinels()).extracting(RedisURI::getPort).containsExactly(26379, 1, 26379);
	}

	@Test
	public void shouldNotChooseADatabaseThatIsNotConfigured() {

		// act

		var material = RedisUtils.createSentinel(withDatabase(5, false), "mymaster", "s1.example", tlsDisabled());

		// assert

		assertThat(material.redisUri().getDatabase()).isZero();
	}

	// the password is for the Redis servers: the documentation says that a Sentinel gets none

	@Test
	public void shouldNotSendTheCredentialsToTheSentinels() {

		// arrange

		var settings = new RedisUtils.Settings(null, 6379, 0, false, "user", "secret", "kete", 7, 3);

		// act

		var material = RedisUtils.createSentinel(settings, "mymaster", "s1.example,s2.example", tlsDisabled());

		// assert

		assertThat(material.redisUri().getSentinels()).extracting(sentinel -> sentinel.toURI().getUserInfo()).containsExactly(null, null);
	}

	// the certificate is checked at the Sentinels as well: they say where the password goes

	@Test
	public void shouldUseTlsForTheSentinelsToo() {

		// arrange

		var tls = TlsMaterial.builder().withEnabled(true).build();
		tls.setVerifyHostname(true);

		// act

		var material = RedisUtils.createSentinel(withDatabase(0, false), "mymaster", "s1.example,s2.example", tls);

		// assert

		assertThat(material.redisUri().getSentinels()).allSatisfy(sentinel -> {
			assertThat(sentinel.isSsl()).isTrue();
			assertThat(sentinel.isVerifyPeer()).isTrue();
		});
	}

	@Test
	public void shouldThrowWhenMasterIdBlank() {

		for (var blank : new String[] { null, "", " " }) {

			// act

			var thrown = catchThrowable(() -> RedisUtils.createSentinel(withDatabase(0, false), blank, "s1.example", tlsDisabled()));

			// assert

			assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("sentinelMasterId is required for sentinel mode");
		}
	}

	@Test
	public void shouldThrowWhenNodesBlank() {

		for (var blank : new String[] { null, "", " " }) {

			// act

			var thrown = catchThrowable(() -> RedisUtils.createSentinel(withDatabase(0, false), "mymaster", blank, tlsDisabled()));

			// assert

			assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("sentinelNodes is required for sentinel mode");
		}
	}
}
