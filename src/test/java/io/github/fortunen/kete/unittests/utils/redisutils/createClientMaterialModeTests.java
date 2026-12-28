package io.github.fortunen.kete.unittests.utils.redisutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.utils.RedisUtils;
import io.lettuce.core.ClientOptions.DisconnectedBehavior;
import io.lettuce.core.ClientOptions;
import io.lettuce.core.RedisURI;
import io.lettuce.core.cluster.ClusterClientOptions;

public class createClientMaterialModeTests {

	private static final RedisUtils.Settings SETTINGS = new RedisUtils.Settings("redis.example", 6380, 2, true, "us er", "p@ss:ü", "kete", 7, 3);

	private static TlsMaterial tlsDisabled() {
		return TlsMaterial.builder().build();
	}

	private static RedisUtils.Settings withCredentials(String username, String password) {
		return new RedisUtils.Settings("redis.example", 6379, 0, false, username, password, "kete", 7, 3);
	}

	private static RedisUtils.ClientMaterial create(String mode, RedisUtils.Settings settings, TlsMaterial tls) {
		return RedisUtils.createClientMaterial(mode, settings, new MapConfiguration(Map.of(
			"sentinel-master-id", " mymaster\t",
			"sentinel-nodes", " s1.example:26380, s2.example ",
			"cluster-nodes", " n1.example:7001, n2.example "
		)), tls);
	}

	// everything that a URI holds, in one text

	private static List<String> textsOf(RedisUtils.ClientMaterial material) {
		return (material.redisUri() == null ? material.clusterNodeUris() : List.of(material.redisUri())).stream().map(RedisURI::toURI).map(Object::toString).toList();
	}

	private static void assertFailsFastAndReconnects(ClientOptions clientOptions) {
		assertThat(clientOptions.isAutoReconnect()).isTrue();
		assertThat(clientOptions.getDisconnectedBehavior()).isEqualTo(DisconnectedBehavior.REJECT_COMMANDS);
		assertThat(clientOptions.getSocketOptions().getConnectTimeout()).isEqualTo(Duration.ofSeconds(3));
		assertThat(clientOptions.getSslOptions()).isSameAs(ClientOptions.DEFAULT_SSL_OPTIONS);
	}

	@Test
	public void shouldConnectToTheHostInStandaloneMode() {

		// act

		var material = create("standalone", SETTINGS, tlsDisabled());

		// assert

		assertThat(textsOf(material)).containsExactly("redis://us+er:p%40ss%3A%C3%BC@redis.example:6380/2?clientName=kete&timeout=7s");
		assertFailsFastAndReconnects(material.clientOptions());
		assertThat(material.clusterNodeUris()).isNull();
		assertThat(material.clusterClientOptions()).isNull();
	}

	@Test
	public void shouldAskTheSentinelsForTheHostInSentinelMode() {

		// act

		var material = create("sentinel", SETTINGS, tlsDisabled());

		// assert

		assertThat(textsOf(material)).containsExactly("redis-sentinel://us+er:p%40ss%3A%C3%BC@s1.example:26380,s2.example/2?clientName=kete&sentinelMasterId=mymaster&timeout=7s");
		assertFailsFastAndReconnects(material.clientOptions());
		assertThat(material.clusterNodeUris()).isNull();
		assertThat(material.clusterClientOptions()).isNull();
	}

	// a cluster has no databases to choose from

	@Test
	public void shouldConnectToEveryNodeInClusterMode() {

		// act

		var material = create("cluster", SETTINGS, tlsDisabled());

		// assert

		assertThat(textsOf(material)).containsExactly(
			"redis://us+er:p%40ss%3A%C3%BC@n1.example:7001?clientName=kete&timeout=7s",
			"redis://us+er:p%40ss%3A%C3%BC@n2.example:6380?clientName=kete&timeout=7s"
		);
		assertFailsFastAndReconnects(material.clusterClientOptions());
		assertThat(material.redisUri()).isNull();
		assertThat(material.clientOptions()).isNull();
	}

	@Test
	public void shouldSendOnlyTheCredentialsThatRedisCanUse() {

		for (var mode : List.of("standalone", "cluster")) {

			// act

			var passwordOnly = create(mode, withCredentials(" ", "secret"), tlsDisabled());
			var usernameOnly = create(mode, withCredentials("user", " "), tlsDisabled());
			var nothing = create(mode, withCredentials(null, null), tlsDisabled());

			// assert

			assertThat(textsOf(passwordOnly).getFirst()).startsWith("redis://secret@");
			assertThat(textsOf(usernameOnly).getFirst()).doesNotContain("user", "@");
			assertThat(textsOf(nothing).getFirst()).doesNotContain("@");
		}
	}

	// documented: without verify-hostname, the Redis client does not check the certificate at all

	@Test
	public void shouldCheckTheCertificateOnlyWhenAsked() {

		for (var mode : List.of("standalone", "sentinel", "cluster")) {

			// arrange

			var verifying = TlsMaterial.builder().withEnabled(true).build();
			verifying.setVerifyHostname(true);
			var notVerifying = TlsMaterial.builder().withEnabled(true).build();

			// act

			var withCheck = create(mode, SETTINGS, verifying);
			var withoutCheck = create(mode, SETTINGS, notVerifying);

			// assert

			assertThat(textsOf(withCheck)).allSatisfy(text -> assertThat(text).startsWith("rediss").doesNotContain("verifyPeer"));
			assertThat(textsOf(withoutCheck)).allSatisfy(text -> assertThat(text).startsWith("rediss").contains("verifyPeer=NONE"));
		}
	}

	@Test
	public void shouldKeepTheConnectTimeoutOfTheLibraryWhenItIsZero() {

		// arrange

		var settings = new RedisUtils.Settings("redis.example", 6379, 0, false, null, null, "kete", 0, 0);

		// act

		var standalone = create("standalone", settings, tlsDisabled());
		var sentinel = create("sentinel", settings, tlsDisabled());
		var cluster = create("cluster", settings, tlsDisabled());

		// assert

		assertThat(standalone.clientOptions().getSocketOptions().getConnectTimeout()).isEqualTo(ClientOptions.create().getSocketOptions().getConnectTimeout());
		assertThat(sentinel.clientOptions().getSocketOptions().getConnectTimeout()).isEqualTo(ClientOptions.create().getSocketOptions().getConnectTimeout());
		assertThat(cluster.clusterClientOptions().getSocketOptions().getConnectTimeout()).isEqualTo(ClusterClientOptions.create().getSocketOptions().getConnectTimeout());
		assertThat(standalone.redisUri().getTimeout()).isZero();
	}

	@Test
	public void shouldReadTheSettingsOfAModeOnlyInThatMode() {

		// arrange

		var nothing = new MapConfiguration(Map.of());

		// act

		var material = RedisUtils.createClientMaterial("standalone", SETTINGS, nothing, tlsDisabled());

		// assert

		assertThat(material.redisUri().getSentinels()).isEmpty();
	}

	@Test
	public void shouldNameTheSettingThatTheModeNeeds() {

		for (var blank : new String[] { "", " \t" }) {

			// arrange

			var withoutMaster = new MapConfiguration(Map.of("sentinel-master-id", blank, "sentinel-nodes", "s1.example", "cluster-nodes", "n1.example"));
			var withoutNodes = new MapConfiguration(Map.of("sentinel-master-id", "mymaster", "sentinel-nodes", blank, "cluster-nodes", blank));

			// act

			var masterMissing = catchThrowable(() -> RedisUtils.createClientMaterial("sentinel", SETTINGS, withoutMaster, tlsDisabled()));
			var sentinelsMissing = catchThrowable(() -> RedisUtils.createClientMaterial("sentinel", SETTINGS, withoutNodes, tlsDisabled()));
			var nodesMissing = catchThrowable(() -> RedisUtils.createClientMaterial("cluster", SETTINGS, withoutNodes, tlsDisabled()));

			// assert

			assertThat(masterMissing).isInstanceOf(IllegalStateException.class).hasMessage("sentinel-master-id is required for sentinel mode");
			assertThat(sentinelsMissing).isInstanceOf(IllegalStateException.class).hasMessage("sentinel-nodes is required for sentinel mode");
			assertThat(nodesMissing).isInstanceOf(IllegalStateException.class).hasMessage("cluster-nodes is required for cluster mode");
		}
	}

	@Test
	public void shouldNameTheSettingThatTheModeNeedsWhenItIsNotThere() {

		// arrange

		var nothing = new MapConfiguration(Map.of());

		// act

		var masterMissing = catchThrowable(() -> RedisUtils.createClientMaterial("sentinel", SETTINGS, nothing, tlsDisabled()));
		var nodesMissing = catchThrowable(() -> RedisUtils.createClientMaterial("cluster", SETTINGS, nothing, tlsDisabled()));

		// assert

		assertThat(masterMissing).isInstanceOf(IllegalStateException.class).hasMessage("sentinel-master-id is required for sentinel mode");
		assertThat(nodesMissing).isInstanceOf(IllegalStateException.class).hasMessage("cluster-nodes is required for cluster mode");
	}

	@Test
	public void shouldThrowForAnyOtherMode() {

		for (var mode : List.of("", " ", "Cluster", " cluster", "replica'")) {

			// act

			var thrown = catchThrowable(() -> create(mode, SETTINGS, tlsDisabled()));

			// assert

			assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("unsupported mode: '" + mode + "' — valid options: standalone, sentinel, cluster");
		}
	}

	@Test
	public void shouldThrowWhenModeNull() {

		// act

		var thrown = catchThrowable(() -> create(null, SETTINGS, tlsDisabled()));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("mode is required");
	}

	@Test
	public void shouldThrowWhenConfigurationNull() {

		// act

		var thrown = catchThrowable(() -> RedisUtils.createClientMaterial("standalone", SETTINGS, null, tlsDisabled()));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("configuration is required");
	}

	@Test
	public void shouldThrowInEveryModeWhenSettingsNull() {

		for (var mode : List.of("standalone", "sentinel", "cluster")) {

			// act

			var thrown = catchThrowable(() -> create(mode, null, tlsDisabled()));

			// assert

			assertThat(thrown).as(mode).isInstanceOf(IllegalStateException.class).hasMessage("settings is required");
		}
	}

	@Test
	public void shouldThrowInEveryModeWhenTlsNull() {

		for (var mode : List.of("standalone", "sentinel", "cluster")) {

			// act

			var thrown = catchThrowable(() -> create(mode, SETTINGS, null));

			// assert

			assertThat(thrown).as(mode).isInstanceOf(IllegalStateException.class).hasMessage("tls is required");
		}
	}

	@Test
	public void shouldNotOverflowWithTheLongestConnectTimeout() {

		// arrange

		var settings = new RedisUtils.Settings("redis.example", 6379, 0, false, null, null, "kete", 7, Integer.MAX_VALUE);

		// act

		var standalone = RedisUtils.createStandalone(settings, TlsMaterial.builder().build());
		var cluster = RedisUtils.createCluster(settings, "node-1:7000", TlsMaterial.builder().build());

		// assert

		assertThat(standalone.clientOptions().getSocketOptions().getConnectTimeout()).isEqualTo(Duration.ofMillis(Integer.MAX_VALUE));
		assertThat(cluster.clusterClientOptions().getSocketOptions().getConnectTimeout()).isEqualTo(Duration.ofMillis(Integer.MAX_VALUE));
	}
}
