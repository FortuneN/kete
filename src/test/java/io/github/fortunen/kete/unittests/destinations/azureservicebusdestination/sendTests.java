package io.github.fortunen.kete.unittests.destinations.azureservicebusdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.azure.messaging.servicebus.ServiceBusClientBuilder.ServiceBusSenderClientBuilder;
import com.azure.messaging.servicebus.ServiceBusClientBuilder;
import com.azure.messaging.servicebus.ServiceBusMessage;
import com.azure.messaging.servicebus.ServiceBusSenderClient;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.destinations.azureservicebus.AzureServiceBusDestination;
import io.github.fortunen.kete.utils.ValidationUtils;

public class sendTests {

	private static AzureServiceBusDestination destination;

	@BeforeAll
	static void setUp() {
		destination = new AzureServiceBusDestination();
	}

	@AfterAll
	static void tearDown() {
		ValidationUtils.tryClose(destination, "destination");
	}

	@Test
	public void shouldSendMessageToQueue() {

		// arrange

		var senderClient = mock(ServiceBusSenderClient.class);
		destination.setSenderClient(senderClient);
		destination.setQueue("test-queue");
		destination.setHasQueue(true);
		destination.setHasTopic(false);
		destination.setQueueTemplated(false);
		destination.setTopicTemplated(false);
		destination.setHasSubject(false);
		destination.setHasSessionId(false);
		destination.setCustomHeadersEntrySet(Set.of());

		var body = "test-body".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("test-realm", "evt-001", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		destination.doSend(message);

		// assert

		var captor = ArgumentCaptor.forClass(ServiceBusMessage.class);
		verify(senderClient).sendMessage(captor.capture());
		var sbMessage = captor.getValue();
		assertThat(sbMessage.getBody().toBytes()).isEqualTo(body);
		assertThat(sbMessage.getContentType()).isEqualTo("application/json");
		assertThat(sbMessage.getApplicationProperties()).containsEntry(Constants.MESSAGE_HEADER_EVENT_KIND, Constants.EVENT);
		assertThat(sbMessage.getApplicationProperties()).containsEntry(Constants.MESSAGE_HEADER_EVENT_TYPE, "LOGIN");
		assertThat(sbMessage.getApplicationProperties()).containsEntry(Constants.MESSAGE_HEADER_CONTENT_TYPE, "application/json");
	}

	@Test
	public void shouldSetSubjectAndSessionId() {

		// arrange

		var senderClient = mock(ServiceBusSenderClient.class);
		destination.setSenderClient(senderClient);
		destination.setQueue("test-queue");
		destination.setHasQueue(true);
		destination.setHasTopic(false);
		destination.setQueueTemplated(false);
		destination.setTopicTemplated(false);
		destination.setHasSubject(true);
		destination.setSubject("my-subject");
		destination.setSubjectTemplated(false);
		destination.setHasSessionId(true);
		destination.setSessionId("session-1");
		destination.setSessionIdTemplated(false);
		destination.setCustomHeadersEntrySet(Set.of());

		var body = "test-body".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("test-realm", "evt-001", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		destination.doSend(message);

		// assert

		var captor = ArgumentCaptor.forClass(ServiceBusMessage.class);
		verify(senderClient).sendMessage(captor.capture());
		var sbMessage = captor.getValue();
		assertThat(sbMessage.getSubject()).isEqualTo("my-subject");
		assertThat(sbMessage.getSessionId()).isEqualTo("session-1");
	}

	@Test
	public void shouldRejectNullMessage() {

		// act

		var thrown = catchThrowable(() -> destination.doSend(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class);
	}

	private static ServiceBusSenderClientBuilder useSenderBuilder(AzureServiceBusDestination destination, ServiceBusSenderClient senderClient) {

		var serviceBusClientBuilder = mock(ServiceBusClientBuilder.class);
		var senderBuilder = mock(ServiceBusSenderClientBuilder.class, RETURNS_SELF);

		when(senderBuilder.buildClient()).thenReturn(senderClient);
		when(serviceBusClientBuilder.sender()).thenReturn(senderBuilder);
		destination.setServiceBusClientBuilder(serviceBusClientBuilder);

		return senderBuilder;
	}

	@Test
	public void shouldSendToTemplatedQueueWithOneSenderPerQueue() {

		// arrange

		var destination = new AzureServiceBusDestination();
		var senderClient = mock(ServiceBusSenderClient.class);
		var senderBuilder = useSenderBuilder(destination, senderClient);
		destination.setHasQueue(true);
		destination.setQueueTemplated(true);
		destination.setQueue("events-${realmLowerCase}");
		destination.setCustomHeadersEntrySet(Set.of());

		var body = "test-body".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("my-realm", "evt-001", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		destination.doSend(message);
		destination.doSend(message);

		// assert

		verify(senderBuilder, times(1)).queueName("events-my-realm");
		verify(senderClient, times(2)).sendMessage(any(ServiceBusMessage.class));
	}

	@Test
	public void shouldSendToTemplatedTopic() {

		// arrange

		var destination = new AzureServiceBusDestination();
		var senderClient = mock(ServiceBusSenderClient.class);
		var senderBuilder = useSenderBuilder(destination, senderClient);
		destination.setHasTopic(true);
		destination.setTopicTemplated(true);
		destination.setTopic("events-${eventTypeLowerCase}");
		destination.setCustomHeadersEntrySet(Set.of());

		var body = "test-body".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("my-realm", "evt-001", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		destination.doSend(message);

		// assert

		verify(senderBuilder).topicName("events-login");
		verify(senderClient).sendMessage(any(ServiceBusMessage.class));
	}

	@Test
	public void shouldSendToFixedTopicWithTemplatedSubjectAndSessionId() {

		// arrange

		var destination = new AzureServiceBusDestination();
		var senderClient = mock(ServiceBusSenderClient.class);
		destination.setHasTopic(true);
		destination.setTopic("keycloak-events");
		destination.setSenderClient(senderClient);
		destination.setHasSubject(true);
		destination.setSubjectTemplated(true);
		destination.setSubject("keycloak.${eventTypeLowerCase}");
		destination.setHasSessionId(true);
		destination.setSessionIdTemplated(true);
		destination.setSessionId("session-${realmLowerCase}");
		destination.setCustomHeadersEntrySet(Set.of());

		var body = "test-body".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("my-realm", "evt-001", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		destination.doSend(message);

		// assert

		var captor = ArgumentCaptor.forClass(ServiceBusMessage.class);
		verify(senderClient).sendMessage(captor.capture());
		assertThat(captor.getValue().getSubject()).isEqualTo("keycloak.login");
		assertThat(captor.getValue().getSessionId()).isEqualTo("session-my-realm");
	}

	@Test
	public void shouldAddCustomHeadersAsApplicationProperties() {

		// arrange

		var senderClient = mock(ServiceBusSenderClient.class);
		destination.setSenderClient(senderClient);
		destination.setQueue("test-queue");
		destination.setHasQueue(true);
		destination.setHasTopic(false);
		destination.setQueueTemplated(false);
		destination.setTopicTemplated(false);
		destination.setHasSubject(false);
		destination.setHasSessionId(false);
		destination.setCustomHeadersEntrySet(Set.of(Map.entry("x-source", "keycloak")));

		var body = "test-body".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("test-realm", "evt-001", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		destination.doSend(message);

		// assert

		var sent = ArgumentCaptor.forClass(ServiceBusMessage.class);
		verify(senderClient).sendMessage(sent.capture());
		assertThat(sent.getValue().getApplicationProperties())
			.containsEntry("x-source", "keycloak")
			.containsEntry(Constants.MESSAGE_HEADER_EVENT_TYPE, "LOGIN");
	}
}
