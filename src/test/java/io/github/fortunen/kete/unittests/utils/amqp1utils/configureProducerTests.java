package io.github.fortunen.kete.unittests.utils.amqp1utils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.Amqp1Utils;
import jakarta.jms.DeliveryMode;
import jakarta.jms.JMSException;
import jakarta.jms.MessageProducer;

public class configureProducerTests {

	@Test
	public void shouldUseEverySetting() throws Exception {

		// arrange

		var producer = mock(MessageProducer.class);

		// act

		Amqp1Utils.configureProducer(producer, DeliveryMode.PERSISTENT, 9, 60);

		// assert

		verify(producer).setPriority(9);
		verify(producer).setDeliveryMode(DeliveryMode.PERSISTENT);
		verify(producer).setTimeToLive(60_000);
		verifyNoMoreInteractions(producer);
	}

	@Test
	public void shouldKeepThePriorityOfTheClientWhenNotConfigured() throws Exception {

		// arrange

		var producer = mock(MessageProducer.class);

		// act

		Amqp1Utils.configureProducer(producer, DeliveryMode.NON_PERSISTENT, null, 0);

		// assert - messages with a time to live of zero never expire

		verify(producer).setDeliveryMode(DeliveryMode.NON_PERSISTENT);
		verify(producer).setTimeToLive(0);
		verifyNoMoreInteractions(producer);
	}

	@Test
	public void shouldSetTheLowestPriority() throws Exception {

		// arrange

		var producer = mock(MessageProducer.class);

		// act

		Amqp1Utils.configureProducer(producer, DeliveryMode.PERSISTENT, 0, 0);

		// assert

		verify(producer).setPriority(0);
	}

	@Test
	public void shouldNotOverflowWithATimeToLiveOfManyYears() throws Exception {

		// arrange

		var producer = mock(MessageProducer.class);

		// act

		Amqp1Utils.configureProducer(producer, DeliveryMode.PERSISTENT, null, Integer.MAX_VALUE);

		// assert

		verify(producer).setTimeToLive(2_147_483_647_000L);
	}

	@Test
	public void shouldPassOnTheExceptionOfTheClient() throws Exception {

		// arrange

		var producer = mock(MessageProducer.class);
		var closed = new JMSException("The MessageProducer is closed");
		doThrow(closed).when(producer).setDeliveryMode(DeliveryMode.PERSISTENT);

		// act

		var thrown = catchThrowable(() -> Amqp1Utils.configureProducer(producer, DeliveryMode.PERSISTENT, null, 0));

		// assert

		assertThat(thrown).isSameAs(closed);
	}

	@Test
	public void shouldThrowWhenProducerNull() {

		// act

		var thrown = catchThrowable(() -> Amqp1Utils.configureProducer(null, DeliveryMode.PERSISTENT, 4, 0));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("producer is required");
	}
}
