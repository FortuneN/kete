package io.github.fortunen.kete.unittests.utils.socketioutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.SocketIOUtils;

public class createSocketUrlTests {

	private static final String URL = "http://hub.example:3000";

	@Test
	public void shouldAddTheNamespaceAsPath() {

		// act

		var withSlash = SocketIOUtils.createSocketUrl(URL, "/events");
		var withoutSlash = SocketIOUtils.createSocketUrl(URL, "events");
		var nested = SocketIOUtils.createSocketUrl(URL, "tenants/1");
		var root = SocketIOUtils.createSocketUrl(URL, "/");

		// assert

		assertThat(withSlash).isEqualTo("http://hub.example:3000/events");
		assertThat(withoutSlash).isEqualTo("http://hub.example:3000/events");
		assertThat(nested).isEqualTo("http://hub.example:3000/tenants/1");
		assertThat(root).isEqualTo("http://hub.example:3000/");
	}

	@Test
	public void shouldKeepTheUrlWithoutNamespace() {

		for (var namespace : new String[] { null, "", "  " }) {

			// act

			var socketUrl = SocketIOUtils.createSocketUrl("https://hub.example/tenant?x=1", namespace);

			// assert

			assertThat(socketUrl).isEqualTo("https://hub.example/tenant?x=1");
		}
	}

	// Socket.IO reads the namespace from the path: a second slash, or a namespace in the query, means another one

	@Test
	public void shouldAddTheNamespaceBetweenThePathAndTheQuery() {

		// act & assert

		assertThat(SocketIOUtils.createSocketUrl("http://hub.example:3000/", "/events")).isEqualTo("http://hub.example:3000/events");
		assertThat(SocketIOUtils.createSocketUrl("http://hub.example:3000//", "events")).isEqualTo("http://hub.example:3000/events");
		assertThat(SocketIOUtils.createSocketUrl("http://hub.example:3000?token=1", "/events")).isEqualTo("http://hub.example:3000/events?token=1");
		assertThat(SocketIOUtils.createSocketUrl("http://hub.example:3000/?token=a/b?c", "events")).isEqualTo("http://hub.example:3000/events?token=a/b?c");
		assertThat(SocketIOUtils.createSocketUrl("http://hub.example/base/?", "events")).isEqualTo("http://hub.example/base/events?");
	}

	@Test
	public void shouldThrowWhenUrlNull() {

		// act

		var thrown = catchThrowable(() -> SocketIOUtils.createSocketUrl(null, "events"));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("url is required");
	}
}
