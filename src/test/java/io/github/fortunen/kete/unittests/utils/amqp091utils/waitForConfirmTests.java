package io.github.fortunen.kete.unittests.utils.amqp091utils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import java.io.IOException;
import java.util.concurrent.TimeoutException;

import org.junit.jupiter.api.Test;

import com.rabbitmq.client.Channel;

import io.github.fortunen.kete.utils.Amqp091Utils;

public class waitForConfirmTests {

	@Test
	public void shouldWaitForTheBrokerWithTheGivenLimit() throws Exception {

		// arrange

		var channel = mock(Channel.class);

		// act

		Amqp091Utils.waitForConfirm(channel, 30_000);

		// assert

		verify(channel).waitForConfirmsOrDie(30_000);
		verifyNoMoreInteractions(channel);
	}

	@Test
	public void shouldPassOnTheRefusalOfTheBroker() throws Exception {

		// arrange

		var channel = mock(Channel.class);
		var refusal = new IOException("nacks received");
		doThrow(refusal).when(channel).waitForConfirmsOrDie(30_000);

		// act

		var thrown = catchThrowable(() -> Amqp091Utils.waitForConfirm(channel, 30_000));

		// assert

		assertThat(thrown).isSameAs(refusal);
	}

	@Test
	public void shouldPassOnThatTheBrokerDidNotAnswerInTime() throws Exception {

		// arrange

		var channel = mock(Channel.class);
		var timeout = new TimeoutException();
		doThrow(timeout).when(channel).waitForConfirmsOrDie(1);

		// act

		var thrown = catchThrowable(() -> Amqp091Utils.waitForConfirm(channel, 1));

		// assert

		assertThat(thrown).isSameAs(timeout);
	}

	@Test
	public void shouldThrowWhenChannelNull() {

		// act

		var thrown = catchThrowable(() -> Amqp091Utils.waitForConfirm(null, 30_000));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("channel is required");
	}
}
