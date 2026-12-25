package io.github.fortunen.kete.unittests.destination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.DestinationConfig;
import io.github.fortunen.kete.contentencodings.GzipContentEncoding;
import io.github.fortunen.kete.contenttransferencodings.Base64ContentTransferEncoding;

class encodePayloadTests {

	private static final byte[] PAYLOAD = "{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8);

	private DestinationConfig config;
	private TestDestination destination;

	@BeforeEach
	void setUp() {
		config = mock(DestinationConfig.class);
		destination = new TestDestination();
		destination.setConfig(config);
	}

	@Test
	void shouldLeavePayloadAloneWithoutEncodings() {

		// act

		var encoded = destination.encodePayload(PAYLOAD);

		// assert

		assertThat(encoded).isEqualTo(PAYLOAD);
	}

	@Test
	void shouldCompressPayload() {

		// arrange

		when(config.getContentEncoding()).thenReturn(new GzipContentEncoding());

		// act

		var encoded = destination.encodePayload(PAYLOAD);

		// assert

		assertThat(encoded).isNotEqualTo(PAYLOAD);
		assertThat(new GzipContentEncoding().decode(encoded)).isEqualTo(PAYLOAD);
	}

	@Test
	void shouldCompressBeforeTurningPayloadIntoText() {

		// arrange

		when(config.getContentEncoding()).thenReturn(new GzipContentEncoding());
		when(config.getContentTransferEncoding()).thenReturn(new Base64ContentTransferEncoding());

		// act

		var encoded = destination.encodePayload(PAYLOAD);

		// assert

		assertThat(new GzipContentEncoding().decode(Base64.getDecoder().decode(encoded))).isEqualTo(PAYLOAD);
	}
}
