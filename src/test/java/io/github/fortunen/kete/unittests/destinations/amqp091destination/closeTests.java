package io.github.fortunen.kete.unittests.destinations.amqp091destination;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.destinations.amqp091.Amqp091Destination;
import io.github.fortunen.kete.utils.ValidationUtils;

public class closeTests {

	private Amqp091Destination destination;

	@BeforeEach
	void setUp() {
		destination = new Amqp091Destination();
	}

	@AfterEach
	void tearDown() {
		ValidationUtils.tryClose(destination, "destination");
	}

	@Test
	public void shouldCloseChannelAndConnection() throws Exception {

		// arrange

		var channel = mock(Channel.class);
		var connection = mock(Connection.class);
		destination.setChannel(channel);
		destination.setConnection(connection);

		// act

		destination.close();

		// assert

		verify(channel).close();
		verify(connection).close();
	}

	@Test
	public void shouldHandleNullChannelAndConnection() {

		// arrange

		destination.setChannel(null);
		destination.setConnection(null);

		// act & assert

		assertThatCode(() -> destination.close()).doesNotThrowAnyException();
	}
}
