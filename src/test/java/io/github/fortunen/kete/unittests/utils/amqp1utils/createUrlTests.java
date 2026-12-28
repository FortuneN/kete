package io.github.fortunen.kete.unittests.utils.amqp1utils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.Amqp1Utils;

public class createUrlTests {

	@Test
	public void shouldHaveNoOptionsWhenNoTimeoutIsConfigured() {

		// act

		var url = Amqp1Utils.createUrl("amqp", "broker.example", 5672, null, null);

		// assert

		assertThat(url).isEqualTo("amqp://broker.example:5672");
	}

	@Test
	public void shouldAddTheIdleTimeoutInMilliseconds() {

		// act

		var url = Amqp1Utils.createUrl("amqps", "broker.example", 5671, 90, null);

		// assert

		assertThat(url).isEqualTo("amqps://broker.example:5671?amqp.idleTimeout=90000");
	}

	@Test
	public void shouldAddTheSendTimeoutInMilliseconds() {

		// act

		var url = Amqp1Utils.createUrl("amqpwss", "broker.example", 443, null, 15);

		// assert

		assertThat(url).isEqualTo("amqpwss://broker.example:443?jms.sendTimeout=15000");
	}

	@Test
	public void shouldAddBothTimeouts() {

		// act

		var url = Amqp1Utils.createUrl("amqp", "broker.example", 5672, 90, 15);

		// assert

		assertThat(url).isEqualTo("amqp://broker.example:5672?amqp.idleTimeout=90000&jms.sendTimeout=15000");
	}

	@Test
	public void shouldSendAnIdleTimeoutOfZeroToSwitchItOff() {

		// act

		var url = Amqp1Utils.createUrl("amqp", "broker.example", 5672, 0, null);

		// assert

		assertThat(url).isEqualTo("amqp://broker.example:5672?amqp.idleTimeout=0");
	}

	@Test
	public void shouldNotOverflowWithTheLongestSendTimeout() {

		// act

		var url = Amqp1Utils.createUrl("amqp", "broker.example", 5672, null, Integer.MAX_VALUE);

		// assert

		assertThat(url).isEqualTo("amqp://broker.example:5672?jms.sendTimeout=2147483647000");
	}

	@Test
	public void shouldKeepAnIpv6Address() {

		// act

		var url = Amqp1Utils.createUrl("amqp", "[::1]", 65535, null, null);

		// assert

		assertThat(url).isEqualTo("amqp://[::1]:65535");
	}

	@Test
	public void shouldThrowWhenSchemeMissing() {

		for (var scheme : new String[] { null, "", "  " }) {

			// act

			var thrown = catchThrowable(() -> Amqp1Utils.createUrl(scheme, "broker.example", 5672, null, null));

			// assert

			assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("scheme is required");
		}
	}

	@Test
	public void shouldThrowWhenHostMissing() {

		for (var host : new String[] { null, "", "  " }) {

			// act

			var thrown = catchThrowable(() -> Amqp1Utils.createUrl("amqp", host, 5672, null, null));

			// assert

			assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("host is required");
		}
	}

	@Test
	public void shouldNotOverflowWithTheLongestIdleTimeout() {

		// act

		var url = Amqp1Utils.createUrl("amqp", "broker.example", 5672, Integer.MAX_VALUE, null);

		// assert

		assertThat(url).isEqualTo("amqp://broker.example:5672?amqp.idleTimeout=2147483647");
	}
}
