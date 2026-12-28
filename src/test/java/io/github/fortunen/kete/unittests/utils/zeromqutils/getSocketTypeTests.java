package io.github.fortunen.kete.unittests.utils.zeromqutils;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.zeromq.SocketType;

import io.github.fortunen.kete.utils.ZeroMQUtils;

public class getSocketTypeTests {

	@Test
	public void shouldTranslateTheConfiguredTypes() {

		// act

		var publish = ZeroMQUtils.getSocketType("PUBLISH");
		var push = ZeroMQUtils.getSocketType("PUSH");

		// assert

		assertThat(publish).isEqualTo(SocketType.PUB);
		assertThat(push).isEqualTo(SocketType.PUSH);
	}
}
