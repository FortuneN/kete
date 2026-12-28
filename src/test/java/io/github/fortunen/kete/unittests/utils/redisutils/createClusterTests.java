package io.github.fortunen.kete.unittests.utils.redisutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.Assertions.tuple;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.utils.RedisUtils;
import io.lettuce.core.RedisURI;

public class createClusterTests {

	private static final RedisUtils.Settings SETTINGS = new RedisUtils.Settings(null, 6390, 0, false, null, null, "kete", 7, 3);

	@Test
	public void shouldThrowWhenNodesBlank() {

		for (var blank : new String[] { null, "", " " }) {

			// act

			var thrown = catchThrowable(() -> RedisUtils.createCluster(SETTINGS, blank, TlsMaterial.builder().build()));

			// assert

			assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("clusterNodes is required for cluster mode");
		}
	}

	// a comma too many in an environment variable must not stop the destination

	@Test
	public void shouldLeaveOutEmptyEntries() {

		// act

		var material = RedisUtils.createCluster(SETTINGS, ", ,a.example:7000,, b.example ,c.example:,", TlsMaterial.builder().build());

		// assert

		assertThat(material.clusterNodeUris()).extracting(RedisURI::getHost, RedisURI::getPort).containsExactly(tuple("a.example", 7000), tuple("b.example", 6390), tuple("c.example", 6390));
	}

	@Test
	public void shouldUnderstandIpv6AddressesInBrackets() {

		// act

		var material = RedisUtils.createCluster(SETTINGS, "[::1]:7000, [2001:db8::5] ,[a", TlsMaterial.builder().build());

		// assert

		assertThat(material.clusterNodeUris()).extracting(RedisURI::getHost, RedisURI::getPort).containsExactly(tuple("::1", 7000), tuple("2001:db8::5", 6390), tuple("[a", 6390));
	}

	@Test
	public void shouldThrowWhenOnlyEmptyEntriesAreLeft() {

		for (var nodes : new String[] { ",", " , ,\t" }) {

			// act

			var thrown = catchThrowable(() -> RedisUtils.createCluster(SETTINGS, nodes, TlsMaterial.builder().build()));

			// assert

			assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("cluster-nodes must contain at least one node");
		}
	}

	@Test
	public void shouldNameTheEntryWhosePortIsNoNumber() {

		for (var node : new String[] { "a.example:x", "a.example:", "a.example::7000", "[::1]:x", "a.example:7000x", "a.example:99999999999" }) {

			// act

			var thrown = catchThrowable(() -> RedisUtils.createCluster(SETTINGS, "b.example," + node, TlsMaterial.builder().build()));

			// assert

			if (node.equals("a.example:")) {
				assertThat(thrown).isNull();
			} else {
				assertThat(thrown).as(node).isInstanceOf(IllegalStateException.class).hasMessage("the port of '" + node + "' in cluster-nodes must be a number");
			}
		}
	}
}
