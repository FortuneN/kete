package io.github.fortunen.kete.unittests.destinations.kafkadestination;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.apache.kafka.clients.producer.KafkaProducer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.destinations.kafka.KafkaDestination;
import io.github.fortunen.kete.utils.ValidationUtils;

@SuppressWarnings("unchecked")
public class closeTests {

	private KafkaDestination destination;

	@BeforeEach
	void setUp() {
		destination = new KafkaDestination();
	}

	@AfterEach
	void tearDown() {
		ValidationUtils.tryClose(destination, "destination");
	}

	@Test
	public void shouldCloseProducer() {

		// arrange

		var producer = mock(KafkaProducer.class);
		destination.setProducer(producer);

		// act

		destination.close();

		// assert

		verify(producer).close();
	}

	@Test
	public void shouldHandleNullProducer() {

		// arrange

		destination.setProducer(null);

		// act & assert

		assertThatCode(() -> destination.close()).doesNotThrowAnyException();
	}
}
