package io.github.fortunen.kete.unittests.utils.mqtt5utils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.ArrayList;
import java.util.List;

import org.eclipse.paho.mqttv5.common.packet.MqttProperties;
import org.eclipse.paho.mqttv5.common.packet.UserProperty;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.Mqtt5Utils;

public class createMessageTests {

	private static final UserProperty SOURCE = new UserProperty("X-Source", "keycloak");
	private static final UserProperty EVENT_KIND = new UserProperty("eventkind", "EVENT");
	private static final UserProperty EVENT_TYPE = new UserProperty("eventtype", "LOGIN");

	private static EventMessage createEventMessage(byte[] body) {
		return new EventMessage("test-realm", "evt-001", body, "LOGIN", "application/json", null, Constants.EVENT, null, "success");
	}

	@Test
	public void shouldDescribeTheEvent() {

		// arrange

		var untouched = new MqttProperties();
		var body = new byte[] { 0, (byte) 0xFF, (byte) 0x80, 10, 13, 0 };

		// act

		var message = Mqtt5Utils.createMessage(createEventMessage(body), List.of(SOURCE), 1, false);

		// assert

		assertThat(message.getPayload()).isEqualTo(body);
		assertThat(message.getQos()).isEqualTo(1);
		assertThat(message.isRetained()).isFalse();
		assertThat(message.isDuplicate()).isFalse();
		assertThat(message.getProperties().getContentType()).isEqualTo("application/json");
		assertThat(message.getProperties().getUserProperties()).containsExactly(SOURCE, EVENT_KIND, EVENT_TYPE);
		assertThat(message.getProperties().getTopicAlias()).isEqualTo(untouched.getTopicAlias());
		assertThat(message.getProperties().getPayloadFormat()).isEqualTo(untouched.getPayloadFormat());
		assertThat(message.getProperties().getResponseTopic()).isEqualTo(untouched.getResponseTopic());
		assertThat(message.getProperties().getCorrelationData()).isEqualTo(untouched.getCorrelationData());
		assertThat(message.getProperties().getMessageExpiryInterval()).isEqualTo(untouched.getMessageExpiryInterval());
	}

	@Test
	public void shouldUseEveryQualityOfService() {

		for (var qos : new int[] { 0, 1, 2 }) {

			// act

			var message = Mqtt5Utils.createMessage(createEventMessage(new byte[] { 1 }), List.of(), qos, false);

			// assert

			assertThat(message.getQos()).isEqualTo(qos);
		}
	}

	@Test
	public void shouldAskTheBrokerToRetainTheMessage() {

		// act

		var message = Mqtt5Utils.createMessage(createEventMessage(new byte[] { 1 }), List.of(), 0, true);

		// assert

		assertThat(message.isRetained()).isTrue();
	}

	// a retained message without a payload deletes the one that the broker has kept

	@Test
	public void shouldCarryAnEmptyPayload() {

		// act

		var message = Mqtt5Utils.createMessage(createEventMessage(new byte[0]), List.of(), 1, true);

		// assert

		assertThat(message.getPayload()).isEmpty();
		assertThat(message.isRetained()).isTrue();
	}

	@Test
	public void shouldNotCarryPropertiesFromOneEventToTheNext() {

		// arrange

		var staticUserProperties = new ArrayList<>(List.of(SOURCE));
		var adminMessage = new EventMessage("test-realm", "evt-002", new byte[] { 2 }, "USER_CREATE", "application/xml", "USER", Constants.ADMIN_EVENT, "CREATE", "success");

		// act

		var first = Mqtt5Utils.createMessage(createEventMessage(new byte[] { 1 }), staticUserProperties, 1, false);
		var second = Mqtt5Utils.createMessage(adminMessage, staticUserProperties, 1, false);

		// assert

		assertThat(staticUserProperties).containsExactly(SOURCE);
		assertThat(first.getProperties().getUserProperties()).containsExactly(SOURCE, EVENT_KIND, EVENT_TYPE);
		assertThat(second.getProperties().getUserProperties()).containsExactly(SOURCE, new UserProperty("eventkind", "ADMIN_EVENT"), new UserProperty("eventtype", "USER_CREATE"));
		assertThat(second.getProperties().getContentType()).isEqualTo("application/xml");
	}

	@Test
	public void shouldThrowWhenMessageNull() {

		// act

		var thrown = catchThrowable(() -> Mqtt5Utils.createMessage(null, List.of(), 1, false));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("message is required");
	}

	@Test
	public void shouldThrowWhenStaticUserPropertiesNull() {

		// act

		var thrown = catchThrowable(() -> Mqtt5Utils.createMessage(createEventMessage(new byte[] { 1 }), null, 1, false));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("staticUserProperties is required");
	}
}
