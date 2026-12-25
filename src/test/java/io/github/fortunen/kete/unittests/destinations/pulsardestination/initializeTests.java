package io.github.fortunen.kete.unittests.destinations.pulsardestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

import org.apache.pulsar.client.api.ClientBuilder;
import org.apache.pulsar.client.api.Producer;
import org.apache.pulsar.client.api.ProducerBuilder;
import org.apache.pulsar.client.api.PulsarClient;
import org.apache.pulsar.client.api.PulsarClientException;
import org.apache.pulsar.client.api.PulsarClientException.AuthenticationException;
import org.apache.pulsar.client.api.PulsarClientException.AuthorizationException;
import org.apache.pulsar.client.api.PulsarClientException.NotFoundException;
import org.apache.pulsar.client.api.PulsarClientException.ProducerBusyException;
import org.apache.pulsar.client.api.PulsarClientException.TopicDoesNotExistException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.destinations.pulsar.PulsarDestination;
import io.github.fortunen.kete.destinations.pulsar.PulsarDestinationConfig;

@SuppressWarnings("unchecked")
public class initializeTests {

	private PulsarClient client;
	private Producer<byte[]> producer;
	private PulsarDestination destination;
	private PulsarDestinationConfig config;
	private ProducerBuilder<byte[]> producerBuilder;

	@BeforeEach
	void setUp() throws Exception {

		client = mock(PulsarClient.class);
		producer = mock(Producer.class);
		config = mock(PulsarDestinationConfig.class);
		producerBuilder = mock(ProducerBuilder.class, RETURNS_SELF);

		var clientBuilder = mock(ClientBuilder.class);

		when(clientBuilder.build()).thenReturn(client);
		when(client.newProducer()).thenReturn(producerBuilder);
		when(config.getClientBuilder()).thenReturn(clientBuilder);
		when(config.getOperationTimeoutSeconds()).thenReturn(30);

		destination = new PulsarDestination();
		destination.setConfig(config);
	}

	private void useTopic(String topic, boolean isTemplated) {
		when(config.getTopic()).thenReturn(topic);
		when(config.isTopicTemplated()).thenReturn(isTemplated);
	}

	private void useProducerName(String producerName) {
		when(config.isHasProducerName()).thenReturn(true);
		when(config.getProducerName()).thenReturn(producerName);
	}

	private void answerLookup(PulsarClientException exception) {
		when(client.getPartitionsForTopic(anyString(), anyBoolean())).thenReturn(exception == null ? CompletableFuture.completedFuture(List.of()) : CompletableFuture.failedFuture(exception));
	}

	@Test
	public void shouldVerifyTemplatedTopicWithStandInName() throws Exception {

		// arrange

		useTopic("persistent://public/ns-${realmLowerCase}/${eventTypeLowerCase}", true);
		answerLookup(null);

		// act

		destination.doInitialize();

		// assert

		verify(client).getPartitionsForTopic("persistent://public/ns-kete/kete", true);
		verify(client, never()).newProducer();
	}

	@Test
	public void shouldAcceptAnyAnswerAboutStandInName() {

		for (var answer : List.of(new TopicDoesNotExistException("no topic"), new NotFoundException("not found"), new AuthorizationException("not allowed"))) {

			// arrange

			useTopic("events-${realmLowerCase}", true);
			answerLookup(answer);

			// act

			var thrown = catchThrowable(() -> destination.doInitialize());

			// assert

			assertThat(thrown).as(answer.getMessage()).isNull();
		}
	}

	@Test
	public void shouldFailForTemplatedTopicWhenBrokerRefusesCredentials() {

		// arrange

		useTopic("events-${realmLowerCase}", true);
		answerLookup(new AuthenticationException("bad token"));

		// act

		var thrown = catchThrowable(() -> destination.doInitialize());

		// assert

		assertThat(thrown).isInstanceOf(ExecutionException.class).hasCauseInstanceOf(AuthenticationException.class);
	}

	@Test
	public void shouldFailWhenFixedTopicDoesNotExist() {

		// arrange

		useTopic("events", false);
		answerLookup(new TopicDoesNotExistException("no topic"));

		// act

		var thrown = catchThrowable(() -> destination.doInitialize());

		// assert

		assertThat(thrown).isInstanceOf(ExecutionException.class).hasCauseInstanceOf(TopicDoesNotExistException.class);
	}

	@Test
	public void shouldUseConfiguredProducerNameWhenFree() throws Exception {

		// arrange

		useTopic("events", false);
		useProducerName("keycloak");
		answerLookup(null);
		when(producerBuilder.create()).thenReturn(producer);

		// act

		destination.doInitialize();

		// assert

		assertThat(destination.getDefaultProducer()).isSameAs(producer);
		verify(producerBuilder).producerName("keycloak");
		verify(producerBuilder, never()).producerName(startsWith("keycloak-"));
	}

	@Test
	public void shouldAddUniqueEndingWhenProducerNameIsTaken() throws Exception {

		// arrange

		useTopic("events", false);
		useProducerName("keycloak");
		answerLookup(null);
		when(producerBuilder.create()).thenThrow(new ProducerBusyException("taken")).thenReturn(producer);

		// act

		destination.doInitialize();

		// assert

		assertThat(destination.getDefaultProducer()).isSameAs(producer);
		verify(producerBuilder).producerName("keycloak");
		verify(producerBuilder).producerName(startsWith("keycloak-"));
	}

	@Test
	public void shouldLeaveTheNameToTheBrokerWhenNoneIsConfigured() throws Exception {

		// arrange

		useTopic("events", false);
		answerLookup(null);
		when(producerBuilder.create()).thenReturn(producer);

		// act

		destination.doInitialize();

		// assert

		assertThat(destination.getDefaultProducer()).isSameAs(producer);
		verify(producerBuilder).topic("events");
		verify(producerBuilder, never()).producerName(any());
	}

	@Test
	public void shouldOverrideProducerLimitsOnlyWhenConfigured() throws Exception {

		// arrange

		useTopic("events", false);
		answerLookup(null);
		when(config.getSendTimeoutSeconds()).thenReturn(7);
		when(config.getBatchingMaxMessages()).thenReturn(50);

		// act & assert

		destination.doInitialize();

		verify(producerBuilder, never()).sendTimeout(anyInt(), any());
		verify(producerBuilder, never()).batchingMaxMessages(anyInt());

		// act & assert

		when(config.isHasSendTimeout()).thenReturn(true);
		when(config.isHasBatchingMaxMessages()).thenReturn(true);
		destination.doInitialize();

		verify(producerBuilder).sendTimeout(7, TimeUnit.SECONDS);
		verify(producerBuilder).batchingMaxMessages(50);
	}
}
