package io.github.fortunen.kete.unittests.utils.amqp091utils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.rabbitmq.client.AMQP;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.Amqp091Utils;

public class createPropertiesTests {

	private static EventMessage createMessage() {
		return new EventMessage("test-realm", "evt-001", new byte[] { 1, 2, 3 }, "LOGIN", "application/json", null, Constants.EVENT, null, "success");
	}

	@Test
	public void shouldDescribeTheEvent() {

		// arrange

		var staticHeaders = Map.<String, Object>of("X-Source", "keycloak");

		// act

		var properties = Amqp091Utils.createProperties(createMessage(), staticHeaders, 2, 7, "60000");

		// assert

		assertThat(properties).isEqualTo(new AMQP.BasicProperties.Builder()
			.contentType("application/json")
			.headers(Map.of("X-Source", "keycloak", "eventkind", "EVENT", "eventtype", "LOGIN"))
			.deliveryMode(2)
			.priority(7)
			.expiration("60000")
			.build());
	}

	@Test
	public void shouldLeaveOutPriorityAndExpirationWhenNotConfigured() {

		// act

		var properties = Amqp091Utils.createProperties(createMessage(), Map.of(), 1, null, null);

		// assert

		assertThat(properties).isEqualTo(new AMQP.BasicProperties.Builder()
			.contentType("application/json")
			.headers(Map.of("eventkind", "EVENT", "eventtype", "LOGIN"))
			.deliveryMode(1)
			.build());
	}

	@Test
	public void shouldSendTheLowestPriority() {

		// act

		var properties = Amqp091Utils.createProperties(createMessage(), Map.of(), 2, 0, null);

		// assert

		assertThat(properties.getPriority()).isZero();
	}

	@Test
	public void shouldPreferTheHeadersOfTheEvent() {

		// arrange

		var staticHeaders = Map.<String, Object>of("eventkind", "fake", "eventtype", "fake", "EventType", "another header");

		// act

		var properties = Amqp091Utils.createProperties(createMessage(), staticHeaders, 2, null, null);

		// assert

		assertThat(properties.getHeaders()).isEqualTo(Map.of("eventkind", "EVENT", "eventtype", "LOGIN", "EventType", "another header"));
	}

	@Test
	public void shouldNotCarryHeadersFromOneEventToTheNext() {

		// arrange

		var staticHeaders = new HashMap<String, Object>(Map.of("X-Source", "keycloak"));
		var adminMessage = new EventMessage("test-realm", "evt-002", new byte[0], "USER_CREATE", "application/xml", "USER", Constants.ADMIN_EVENT, "CREATE", "success");

		// act

		var properties = Amqp091Utils.createProperties(createMessage(), staticHeaders, 2, null, null);
		var adminProperties = Amqp091Utils.createProperties(adminMessage, staticHeaders, 2, null, null);

		// assert

		assertThat(staticHeaders).isEqualTo(Map.of("X-Source", "keycloak"));
		assertThat(properties.getHeaders()).isEqualTo(Map.of("X-Source", "keycloak", "eventkind", "EVENT", "eventtype", "LOGIN"));
		assertThat(adminProperties.getHeaders()).isEqualTo(Map.of("X-Source", "keycloak", "eventkind", "ADMIN_EVENT", "eventtype", "USER_CREATE"));
		assertThat(adminProperties.getContentType()).isEqualTo("application/xml");
	}

	@Test
	public void shouldThrowWhenMessageNull() {

		// act

		var thrown = catchThrowable(() -> Amqp091Utils.createProperties(null, Map.of(), 2, null, null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("message is required");
	}

	@Test
	public void shouldThrowWhenStaticHeadersNull() {

		// act

		var thrown = catchThrowable(() -> Amqp091Utils.createProperties(createMessage(), null, 2, null, null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("staticHeaders is required");
	}
}
