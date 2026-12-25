package io.github.fortunen.kete.unittests.destinations.amqp1destination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.jms.Connection;
import jakarta.jms.DeliveryMode;
import jakarta.jms.MessageProducer;
import jakarta.jms.Queue;
import jakarta.jms.Session;
import jakarta.jms.Topic;

import org.apache.qpid.jms.JmsConnectionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.destinations.amqp1.Amqp1Destination;
import io.github.fortunen.kete.destinations.amqp1.Amqp1DestinationConfig;

public class initializeTests {

	private Session session;
	private Connection connection;
	private MessageProducer producer;
	private Amqp1Destination destination;
	private Amqp1DestinationConfig config;

	@BeforeEach
	void setUp() throws Exception {

		session = mock(Session.class);
		connection = mock(Connection.class);
		producer = mock(MessageProducer.class);
		config = mock(Amqp1DestinationConfig.class);

		var connectionFactory = mock(JmsConnectionFactory.class);

		when(session.createProducer(null)).thenReturn(producer);
		when(connectionFactory.createConnection()).thenReturn(connection);
		when(connection.createSession(false, Session.AUTO_ACKNOWLEDGE)).thenReturn(session);

		when(config.getQueueOrTopicName()).thenReturn("keycloak-events");
		when(config.getConnectionFactory()).thenReturn(connectionFactory);

		destination = new Amqp1Destination();
		destination.setConfig(config);
	}

	@Test
	public void shouldStartConnection() throws Exception {

		// act

		destination.doInitialize();

		// assert

		verify(connection).start();
	}

	@Test
	public void shouldApplyDeliverySettingsToProducer() throws Exception {

		// arrange

		when(config.getPriority()).thenReturn(7);
		when(config.isHasPriority()).thenReturn(true);
		when(config.getTimeToLiveSeconds()).thenReturn(60L);
		when(config.getDeliveryMode()).thenReturn(DeliveryMode.NON_PERSISTENT);

		// act

		destination.doInitialize();

		// assert

		verify(producer).setPriority(7);
		verify(producer).setTimeToLive(60_000);
		verify(producer).setDeliveryMode(DeliveryMode.NON_PERSISTENT);
	}

	@Test
	public void shouldKeepDefaultPriorityWhenNotConfigured() throws Exception {

		// act

		destination.doInitialize();

		// assert

		verify(producer, never()).setPriority(anyInt());
	}

	@Test
	public void shouldUseQueueWhenDestinationIsQueue() throws Exception {

		// arrange

		var queue = mock(Queue.class);
		when(config.isDestinationIsQueue()).thenReturn(true);
		when(session.createQueue("keycloak-events")).thenReturn(queue);

		// act

		destination.doInitialize();

		// assert

		assertThat(destination.getJmsDestination()).isSameAs(queue);
	}

	@Test
	public void shouldUseTopicWhenDestinationIsTopic() throws Exception {

		// arrange

		var topic = mock(Topic.class);
		when(session.createTopic("keycloak-events")).thenReturn(topic);

		// act

		destination.doInitialize();

		// assert

		assertThat(destination.getJmsDestination()).isSameAs(topic);
	}

	@Test
	public void shouldNotCreateDestinationForTemplatedName() throws Exception {

		// arrange

		when(config.isDestinationIsQueue()).thenReturn(true);
		when(config.isQueueOrTopicNameTemplated()).thenReturn(true);
		when(config.getQueueOrTopicName()).thenReturn("events-${realmLowerCase}");

		// act

		destination.doInitialize();

		// assert

		verify(session, never()).createQueue(any());
		assertThat(destination.getJmsDestination()).isNull();
	}
}
