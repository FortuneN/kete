package io.github.fortunen.kete.unittests.utils.mqttutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.testutils.ThreadUtils;
import io.github.fortunen.kete.utils.MqttUtils;

public class createClientIdTests {

	@Test
	public void shouldNumberTheClientsOfARoute() {

		// arrange

		var counter = new AtomicInteger(0);

		// act

		var first = MqttUtils.createClientId("kete-login", counter);
		var second = MqttUtils.createClientId("kete-login", counter);

		// assert

		assertThat(first).isEqualTo("kete-login-1");
		assertThat(second).isEqualTo("kete-login-2");
		assertThat(counter).hasValue(2);
	}

	@Test
	public void shouldContinueWithTheCounterOfTheRoute() {

		// act

		var clientId = MqttUtils.createClientId("kete", new AtomicInteger(41));

		// assert

		assertThat(clientId).isEqualTo("kete-42");
	}

	@Test
	public void shouldKeepThePrefixUnchanged() {

		// arrange

		var prefix = " \u00DF\u0130\uD83D\uDE00 ${realm} \"-1";

		// act

		var clientId = MqttUtils.createClientId(prefix, new AtomicInteger(0));

		// assert

		assertThat(clientId).isEqualTo(prefix + "-1");
	}

	// a broker ends the connection of the first client when a second one arrives with the same id

	@Test
	public void shouldNeverGiveTwoClientsTheSameId() {

		// arrange

		var counter = new AtomicInteger(0);
		var clientIds = ConcurrentHashMap.<String>newKeySet();

		// act

		var repeatedIds = ThreadUtils.countWrongAnswers(repetition -> clientIds.add(MqttUtils.createClientId("kete", counter)));

		// assert

		assertThat(repeatedIds).isZero();
		assertThat(clientIds).hasSize(counter.get());
	}

	@Test
	public void shouldThrowWhenCounterNull() {

		// act

		var thrown = catchThrowable(() -> MqttUtils.createClientId("kete", null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("counter is required");
	}
}
