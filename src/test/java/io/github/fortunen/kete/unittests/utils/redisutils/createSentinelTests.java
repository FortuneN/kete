package io.github.fortunen.kete.unittests.utils.redisutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.Assertions.tuple;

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

	// a comma too many in an environment variable must not stop the destination

	@Test
	public void shouldLeaveOutEmptyEntries() {

		// act

		var material = RedisUtils.createSentinel(withDatabase(0, false), "mymaster", ", ,a.example:7000,, b.example ,c.example:,", tlsDisabled());

		// assert

		assertThat(material.redisUri().getSentinels()).extracting(RedisURI::getHost, RedisURI::getPort).containsExactly(tuple("a.example", 7000), tuple("b.example", 26379), tuple("c.example", 26379));
	}

	@Test
	public void shouldUnderstandIpv6AddressesInBrackets() {

		// act

		var material = RedisUtils.createSentinel(withDatabase(0, false), "mymaster", "[::1]:7000, [2001:db8::5] ,[a", tlsDisabled());

		// assert

		assertThat(material.redisUri().getSentinels()).extracting(RedisURI::getHost, RedisURI::getPort).containsExactly(tuple("::1", 7000), tuple("2001:db8::5", 26379), tuple("[a", 26379));
	}

	@Test
	public void shouldThrowWhenOnlyEmptyEntriesAreLeft() {

		for (var nodes : new String[] { ",", " , ,\t" }) {

			// act

			var thrown = catchThrowable(() -> RedisUtils.createSentinel(withDatabase(0, false), "mymaster", nodes, tlsDisabled()));

			// assert

			assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("sentinel-nodes must contain at least one node");
		}
	}

	@Test
	public void shouldNameTheEntryWhosePortIsNoNumber() {

		for (var node : new String[] { "a.example:x", "a.example:", "a.example::7000", "[::1]:x", "a.example:7000x", "a.example:99999999999" }) {

			// act

			var thrown = catchThrowable(() -> RedisUtils.createSentinel(withDatabase(0, false), "mymaster", "b.example," + node, tlsDisabled()));

			// assert

			if (node.equals("a.example:")) {
				assertThat(thrown).isNull();
			} else {
				assertThat(thrown).as(node).isInstanceOf(IllegalStateException.class).hasMessage("the port of '" + node + "' in sentinel-nodes must be a number");
			}
		}
	}
}
