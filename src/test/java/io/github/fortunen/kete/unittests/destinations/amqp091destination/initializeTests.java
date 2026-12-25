package io.github.fortunen.kete.unittests.destinations.amqp091destination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.net.ConnectException;

import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.destinations.amqp091.Amqp091Destination;
import io.github.fortunen.kete.destinations.amqp091.Amqp091DestinationConfig;

public class initializeTests {

	private Channel channel;
	private Amqp091Destination destination;
	private Amqp091DestinationConfig config;
	private ConnectionFactory connectionFactory;

	@BeforeEach
	void setUp() throws Exception {

		channel = mock(Channel.class);
		config = mock(Amqp091DestinationConfig.class);
		connectionFactory = mock(ConnectionFactory.class);

		var connection = mock(Connection.class);

		when(connection.createChannel()).thenReturn(channel);
		when(connectionFactory.newConnection()).thenReturn(connection);
		when(config.getConnectionFactory()).thenReturn(connectionFactory);

		destination = new Amqp091Destination();
		destination.setConfig(config);
	}

	@Test
	public void shouldSelectConfirmsWhenPublisherConfirmsEnabled() throws Exception {

		// arrange

		when(config.isPublisherConfirms()).thenReturn(true);
		when(config.getConfirmTimeoutSeconds()).thenReturn(30);

		// act

		destination.doInitialize();

		// assert

		verify(channel).confirmSelect();
		assertThat(destination.getChannel()).isSameAs(channel);
		assertThat(destination.getConfirmTimeoutMillis()).isEqualTo(30_000);
	}

	@Test
	public void shouldNotSelectConfirmsWhenPublisherConfirmsDisabled() throws Exception {

		// act

		destination.doInitialize();

		// assert

		verify(channel, never()).confirmSelect();
		assertThat(destination.getChannel()).isSameAs(channel);
	}

	@Test
	public void shouldFailWhenBrokerIsUnreachable() throws Exception {

		// arrange

		when(connectionFactory.newConnection()).thenThrow(new ConnectException("Connection refused"));

		// act

		var thrown = catchThrowable(() -> destination.doInitialize());

		// assert

		assertThat(thrown).isInstanceOf(ConnectException.class).hasMessage("Connection refused");
	}
}
