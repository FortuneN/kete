package io.github.fortunen.kete.unittests.utils.azureeventhubsutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.azure.messaging.eventhubs.EventData;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.AzureEventHubsUtils;

public class createEventDataTests {

	private EventMessage createMessage(byte[] body) {
		return new EventMessage("master", "event-1", body, "LOGIN", "application/json", "USER", Constants.EVENT, "CREATE", Constants.SUCCESS);
	}

	@Test
	public void shouldCarryTheBodyAndTheHeadersOfTheEvent() {

		// arrange

		var body = "{\"type\":\"LOGIN\",\"name\":\"\u20AC \uD83D\uDE00\"}".getBytes(StandardCharsets.UTF_8);

		// act

		var result = AzureEventHubsUtils.createEventData(createMessage(body), Set.of());

		// assert

		assertThat(result.getBody()).isEqualTo(body);
		assertThat(result.getProperties()).isEqualTo(Map.of("eventkind", "EVENT", "eventtype", "LOGIN", "contenttype", "application/json"));
	}

	@Test
	public void shouldAddTheCustomHeaders() {

		// arrange

		var customHeaders = Map.of("x-source", "keycloak", "x-text", "\"a\" 'b'\r\n\u20AC ${realm}").entrySet();

		// act

		var result = AzureEventHubsUtils.createEventData(createMessage(new byte[] { 1 }), customHeaders);

		// assert

		assertThat(result.getProperties()).isEqualTo(Map.of(
			"eventkind", "EVENT",
			"eventtype", "LOGIN",
			"contenttype", "application/json",
			"x-source", "keycloak",
			"x-text", "\"a\" 'b'\r\n\u20AC ${realm}"));
	}

	@Test
	public void shouldNotChangeBinaryOrEmptyBodies() {

		for (var body : new byte[][] { { 0, (byte) 0xFF, (byte) 0xC3, 0x28 }, {} }) {

			// act

			var result = AzureEventHubsUtils.createEventData(createMessage(body), Set.of());

			// assert

			assertThat(result.getBody()).isEqualTo(body);
		}
	}

	@Test
	public void shouldLeaveEverythingElseToEventHubs() {

		// arrange

		var untouched = new EventData(new byte[] { 1 });

		// act

		var result = AzureEventHubsUtils.createEventData(createMessage(new byte[] { 1 }), Set.of());

		// assert

		assertThat(result.getMessageId()).isEqualTo(untouched.getMessageId());
		assertThat(result.getContentType()).isEqualTo(untouched.getContentType());
		assertThat(result.getPartitionKey()).isEqualTo(untouched.getPartitionKey());
		assertThat(result.getCorrelationId()).isEqualTo(untouched.getCorrelationId());
		assertThat(result.getSystemProperties()).isEmpty();
	}

	@Test
	public void shouldThrowWhenTheMessageIsNull() {

		// act

		var thrown = catchThrowable(() -> AzureEventHubsUtils.createEventData(null, Set.of()));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("message is required");
	}

	@Test
	public void shouldThrowWhenTheCustomHeadersAreNull() {

		// act

		var thrown = catchThrowable(() -> AzureEventHubsUtils.createEventData(createMessage(new byte[0]), null));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("customHeaders is required");
	}
}
