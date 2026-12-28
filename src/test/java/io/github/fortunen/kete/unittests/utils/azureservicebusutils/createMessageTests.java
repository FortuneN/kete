package io.github.fortunen.kete.unittests.utils.azureservicebusutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.azure.messaging.servicebus.ServiceBusMessage;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.AzureServiceBusUtils;

public class createMessageTests {

	private EventMessage createEvent(byte[] body) {
		return new EventMessage("master", "event-1", body, "LOGIN", "application/json", "USER", Constants.EVENT, "CREATE", Constants.SUCCESS);
	}

	@Test
	public void shouldCarryEverythingThatIsGiven() {

		// arrange

		var body = "{\"type\":\"LOGIN\",\"name\":\"\u20AC \uD83D\uDE00\"}".getBytes(StandardCharsets.UTF_8);
		var customHeaders = Map.of("x-source", "keycloak", "x-text", "\"a\" 'b'\r\n\u20AC ${realm}").entrySet();

		// act

		var result = AzureServiceBusUtils.createMessage(createEvent(body), customHeaders, "login events", "session-1");

		// assert

		assertThat(result.getBody().toBytes()).isEqualTo(body);
		assertThat(result.getContentType()).isEqualTo("application/json");
		assertThat(result.getSubject()).isEqualTo("login events");
		assertThat(result.getSessionId()).isEqualTo("session-1");
		assertThat(result.getApplicationProperties()).isEqualTo(Map.of(
			"eventkind", "EVENT",
			"eventtype", "LOGIN",
			"contenttype", "application/json",
			"x-source", "keycloak",
			"x-text", "\"a\" 'b'\r\n\u20AC ${realm}"));
	}

	@Test
	public void shouldLeaveEverythingElseToServiceBus() {

		// arrange

		var untouched = new ServiceBusMessage(new byte[] { 1 });

		// act

		var result = AzureServiceBusUtils.createMessage(createEvent(new byte[] { 1 }), Set.of(), null, null);

		// assert

		assertThat(result.getSubject()).isNull();
		assertThat(result.getSessionId()).isNull();
		assertThat(result.getTo()).isEqualTo(untouched.getTo());
		assertThat(result.getReplyTo()).isEqualTo(untouched.getReplyTo());
		assertThat(result.getMessageId()).isEqualTo(untouched.getMessageId());
		assertThat(result.getTimeToLive()).isEqualTo(untouched.getTimeToLive());
		assertThat(result.getPartitionKey()).isEqualTo(untouched.getPartitionKey());
		assertThat(result.getCorrelationId()).isEqualTo(untouched.getCorrelationId());
		assertThat(result.getScheduledEnqueueTime()).isEqualTo(untouched.getScheduledEnqueueTime());
		assertThat(result.getApplicationProperties()).isEqualTo(Map.of("eventkind", "EVENT", "eventtype", "LOGIN", "contenttype", "application/json"));
	}

	@Test
	public void shouldNotMixUpTheSubjectAndTheSession() {

		// act

		var withSubject = AzureServiceBusUtils.createMessage(createEvent(new byte[] { 1 }), Set.of(), "login events", null);
		var withSession = AzureServiceBusUtils.createMessage(createEvent(new byte[] { 1 }), Set.of(), null, "session-1");

		// assert

		assertThat(withSubject.getSubject()).isEqualTo("login events");
		assertThat(withSubject.getSessionId()).isNull();
		assertThat(withSession.getSubject()).isNull();
		assertThat(withSession.getSessionId()).isEqualTo("session-1");
	}

	@Test
	public void shouldNotChangeBinaryOrEmptyBodies() {

		for (var body : new byte[][] { { 0, (byte) 0xFF, (byte) 0xC3, 0x28 }, {} }) {

			// act

			var result = AzureServiceBusUtils.createMessage(createEvent(body), Set.of(), null, null);

			// assert

			assertThat(result.getBody().toBytes()).isEqualTo(body);
		}
	}

	@Test
	public void shouldThrowWhenTheSessionIsLongerThanServiceBusAllows() {

		// act

		var longest = AzureServiceBusUtils.createMessage(createEvent(new byte[0]), Set.of(), null, "s".repeat(128));
		var thrown = catchThrowable(() -> AzureServiceBusUtils.createMessage(createEvent(new byte[0]), Set.of(), null, "s".repeat(129)));

		// assert

		assertThat(longest.getSessionId()).hasSize(128);
		assertThat(thrown).isExactlyInstanceOf(IllegalArgumentException.class);
	}

	@Test
	public void shouldThrowWhenTheMessageIsNull() {

		// act

		var thrown = catchThrowable(() -> AzureServiceBusUtils.createMessage(null, Set.of(), null, null));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("message is required");
	}

	@Test
	public void shouldThrowWhenTheCustomHeadersAreNull() {

		// act

		var thrown = catchThrowable(() -> AzureServiceBusUtils.createMessage(createEvent(new byte[0]), null, null, null));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("customHeaders is required");
	}
}
