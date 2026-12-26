package io.github.fortunen.kete.unittests.destinations.pulsardestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.apache.pulsar.client.api.Producer;
import org.apache.pulsar.client.api.PulsarClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.destinations.pulsar.PulsarDestination;
import io.github.fortunen.kete.utils.ValidationUtils;

@SuppressWarnings("unchecked")
public class closeTests {

	private PulsarDestination destination;

	@BeforeEach
	void setUp() {
		destination = new PulsarDestination();
	}

	@AfterEach
	void tearDown() {
		ValidationUtils.tryClose(destination, "destination");
	}

	@Test
	public void shouldCloseProducerAndClient() throws Exception {

		// arrange

		var producer = mock(Producer.class);
		var client = mock(PulsarClient.class);
		destination.setDefaultProducer(producer);
		destination.setClient(client);

		// act

		destination.close();

		// assert

		verify(producer).close();
		verify(client).close();
	}

	@Test
	public void shouldHandleNullProducerAndClient() {

		// arrange

		destination.setDefaultProducer(null);
		destination.setClient(null);

		// act & assert

		assertThatCode(() -> destination.close()).doesNotThrowAnyException();
	}

	@Test
	public void shouldCloseTheProducersOfTemplatedTopics() throws Exception {

		// arrange

		var first = mock(Producer.class);
		var second = mock(Producer.class);
		destination.getProducerCache().put("events-one", first);
		destination.getProducerCache().put("events-two", second);

		// act

		destination.close();

		// assert

		verify(first).close();
		verify(second).close();
		assertThat(destination.getProducerCache()).isEmpty();
	}
}
