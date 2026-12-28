package io.github.fortunen.kete.unittests.utils.gcppubsubutils;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;

import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.pubsub.model.PubsubMessage;

import io.github.fortunen.kete.utils.GcpPubSubUtils;

public class createMessageTests {

	// these bytes need every character in which the alphabets of Base64 differ, and padding

	private static final byte[] BODY = { (byte) 0xFB, (byte) 0xEF, (byte) 0xFF, 0 };

	@Test
	public void shouldCarryTheBodyAndTheAttributes() {

		// arrange

		var attributes = Map.of("eventtype", "LOGIN", "x-text", "\"a\" 'b'\r\n\u20AC ${realm}");

		// act

		var result = GcpPubSubUtils.createMessage(BODY, attributes, null);

		// assert

		assertThat(result.decodeData()).isEqualTo(BODY);
		assertThat(result.getAttributes()).isEqualTo(attributes);
		assertThat(result.getOrderingKey()).isNull();
		assertThat(result.getMessageId()).isNull();
		assertThat(result.getPublishTime()).isNull();
	}

	@Test
	public void shouldSetTheOrderingKey() {

		// act

		var result = GcpPubSubUtils.createMessage(BODY, Map.of(), "realm \u20AC");

		// assert

		assertThat(result.getOrderingKey()).isEqualTo("realm \u20AC");
		assertThat(result.decodeData()).isEqualTo(BODY);
		assertThat(result.getAttributes()).isEmpty();
	}

	@Test
	public void shouldNotMentionTheOrderingKeyWithoutOne() throws Exception {

		// arrange

		var json = GsonFactory.getDefaultInstance();

		// act

		var result = GcpPubSubUtils.createMessage(new byte[] { 1, 2, 3 }, Map.of("eventtype", "LOGIN"), null);

		// assert

		assertThat(json.toString(result)).doesNotContain("orderingKey");
		assertThat(json.fromString(json.toString(result), PubsubMessage.class)).isEqualTo(result);
	}

	@Test
	public void shouldAcceptAnEmptyBody() {

		// act

		var result = GcpPubSubUtils.createMessage(new byte[0], Map.of("eventtype", "LOGIN"), null);

		// assert

		assertThat(result.decodeData()).isEmpty();
	}
}
