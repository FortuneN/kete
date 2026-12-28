package io.github.fortunen.kete.unittests.utils.mqtt3utils;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.Mqtt3Utils;

public class createMessageTests {

	@Test
	public void shouldCarryThePayload() {

		// arrange

		var payload = new byte[] { 0, (byte) 0xFF, (byte) 0x80, 10, 13, 0 };

		// act

		var message = Mqtt3Utils.createMessage(payload, 1, false);

		// assert

		assertThat(message.getPayload()).isEqualTo(payload);
		assertThat(message.getQos()).isEqualTo(1);
		assertThat(message.isRetained()).isFalse();
		assertThat(message.isDuplicate()).isFalse();
	}

	@Test
	public void shouldUseEveryQualityOfService() {

		for (var qos : new int[] { 0, 1, 2 }) {

			// act

			var message = Mqtt3Utils.createMessage(new byte[] { 1 }, qos, false);

			// assert

			assertThat(message.getQos()).isEqualTo(qos);
		}
	}

	@Test
	public void shouldAskTheBrokerToRetainTheMessage() {

		// act

		var message = Mqtt3Utils.createMessage(new byte[] { 1 }, 0, true);

		// assert

		assertThat(message.isRetained()).isTrue();
	}

	// a retained message without a payload deletes the one that the broker has kept

	@Test
	public void shouldCarryAnEmptyPayload() {

		// act

		var message = Mqtt3Utils.createMessage(new byte[0], 1, true);

		// assert

		assertThat(message.getPayload()).isEmpty();
		assertThat(message.isRetained()).isTrue();
	}
}
