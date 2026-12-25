package io.github.fortunen.kete.unittests.destinations.mqtt5destination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.eclipse.paho.mqttv5.client.MqttClient;
import org.eclipse.paho.mqttv5.common.MqttMessage;
import org.eclipse.paho.mqttv5.common.packet.UserProperty;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.destinations.mqtt5.Mqtt5Destination;
import io.github.fortunen.kete.utils.ValidationUtils;

public class sendTests {

	private static Mqtt5Destination destination;

	@BeforeAll
	static void setUp() {
		destination = new Mqtt5Destination();
	}

	@AfterAll
	static void tearDown() {
		ValidationUtils.tryClose(destination, "destination");
	}

	@Test
	public void shouldPublishToTopic() throws Exception {

		// arrange

		var client = mock(MqttClient.class);
		destination.setClient(client);
		destination.setTopic("test/topic");
		destination.setTopicTemplated(false);
		destination.setQos(1);
		destination.setRetained(false);
		destination.setStaticUserProperties(new ArrayList<>());

		var body = "test-body".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("test-realm", "evt-001", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		destination.doSend(message);

		// assert

		verify(client).publish(eq("test/topic"), any(MqttMessage.class));
	}

	@Test
	public void shouldPublishWithTemplatedTopic() throws Exception {

		// arrange

		var client = mock(MqttClient.class);
		destination.setClient(client);
		destination.setTopic("events/${realmLowerCase}");
		destination.setTopicTemplated(true);
		destination.setQos(0);
		destination.setRetained(false);
		destination.setStaticUserProperties(new ArrayList<>());

		var body = "test-body".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("my-realm", "evt-002", body, "LOGOUT", "application/json", null, Constants.EVENT, null, null);

		// act

		destination.doSend(message);

		// assert

		verify(client).publish(eq("events/my-realm"), any(MqttMessage.class));
	}

	@Test
	public void shouldThrowWhenMessageIsNull() {

		// act

		var thrown = catchThrowable(() -> destination.doSend(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class);
		assertThat(thrown.getMessage()).isEqualTo("message is required");
	}

	@Test
	public void shouldPublishTheBodyWithTheConfiguredDeliveryAndProperties() throws Exception {

		// arrange

		var client = mock(MqttClient.class);
		destination.setClient(client);
		destination.setTopic("test/topic");
		destination.setTopicTemplated(false);
		destination.setQos(2);
		destination.setRetained(true);
		destination.setStaticUserProperties(List.of(new UserProperty("x-source", "keycloak")));

		var body = "test-body".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("test-realm", "evt-003", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		destination.doSend(message);

		// assert

		var published = ArgumentCaptor.forClass(MqttMessage.class);
		verify(client).publish(eq("test/topic"), published.capture());
		assertThat(published.getValue().getQos()).isEqualTo(2);
		assertThat(published.getValue().isRetained()).isTrue();
		assertThat(published.getValue().getPayload()).isEqualTo(body);
		assertThat(published.getValue().getProperties().getContentType()).isEqualTo("application/json");
		assertThat(published.getValue().getProperties().getUserProperties()).containsExactlyInAnyOrder(
			new UserProperty("x-source", "keycloak"),
			new UserProperty(Constants.MESSAGE_HEADER_EVENT_KIND, Constants.EVENT),
			new UserProperty(Constants.MESSAGE_HEADER_EVENT_TYPE, "LOGIN"));
	}
}
