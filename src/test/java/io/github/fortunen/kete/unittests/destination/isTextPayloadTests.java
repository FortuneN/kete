package io.github.fortunen.kete.unittests.destination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.ContentEncoding;
import io.github.fortunen.kete.ContentTransferEncoding;
import io.github.fortunen.kete.DestinationConfig;

class isTextPayloadTests {

	private DestinationConfig config;
	private TestDestination destination;

	@BeforeEach
	void setUp() {

		config = mock(DestinationConfig.class);
		destination = new TestDestination();
		destination.setConfig(config);
	}

	@Test
	void shouldFollowContentTypeWhenPayloadIsNotEncoded() {

		// act & assert

		assertThat(destination.isTextPayload("application/json")).isTrue();
		assertThat(destination.isTextPayload("application/cbor")).isFalse();
	}

	@Test
	void shouldTreatCompressedTextAsBinary() {

		// arrange

		when(config.getContentEncoding()).thenReturn(mock(ContentEncoding.class));

		// act & assert

		assertThat(destination.isTextPayload("application/json")).isFalse();
	}

	@Test
	void shouldTreatCompressedTextAsTextAgainOnceTransferEncoded() {

		// arrange

		when(config.getContentEncoding()).thenReturn(mock(ContentEncoding.class));
		when(config.getContentTransferEncoding()).thenReturn(mock(ContentTransferEncoding.class));

		// act & assert

		assertThat(destination.isTextPayload("application/json")).isTrue();
	}
}
