package io.github.fortunen.kete.unittests.destinations.awssqsdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.util.function.Consumer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import io.github.fortunen.kete.destinations.awssqs.AwsSqsDestination;
import io.github.fortunen.kete.destinations.awssqs.AwsSqsDestinationConfig;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.SqsClientBuilder;
import software.amazon.awssdk.services.sqs.model.ListQueuesRequest;
import software.amazon.awssdk.services.sqs.model.MessageAttributeValue;

@SuppressWarnings("unchecked")
public class initializeTests {

	private SqsClient client;
	private AwsSqsDestination destination;
	private AwsSqsDestinationConfig config;

	@BeforeEach
	void setUp() {

		client = mock(SqsClient.class);
		config = mock(AwsSqsDestinationConfig.class);
		var clientBuilder = mock(SqsClientBuilder.class);

		when(clientBuilder.build()).thenReturn(client);
		when(config.getSqsClientBuilder()).thenReturn(clientBuilder);

		destination = new AwsSqsDestination();
		destination.setConfig(config);
	}

	@Test
	public void shouldTakeOverSettingsAndCheckTheConnection() {

		// arrange

		var attributes = Map.of("x-source", MessageAttributeValue.builder().dataType("String").stringValue("keycloak").build());
		when(config.getQueue()).thenReturn("events-${realmLowerCase}");
		when(config.getQueueUrl()).thenReturn("https://sqs.eu-west-1.amazonaws.com/123456789012/events");
		when(config.getQueueUrlBase()).thenReturn("https://sqs.eu-west-1.amazonaws.com/123456789012/");
		when(config.isQueueTemplated()).thenReturn(true);
		when(config.isHasFifoGroupId()).thenReturn(true);
		when(config.getMessageGroupId()).thenReturn("group-1");
		when(config.isHasFifoDeduplicationId()).thenReturn(true);
		when(config.getMessageDeduplicationId()).thenReturn("${eventId}");
		when(config.getStaticAttributes()).thenReturn(attributes);

		// act

		destination.doInitialize();

		// assert

		assertThat(destination.getQueue()).isEqualTo("events-${realmLowerCase}");
		assertThat(destination.getQueueUrl()).isEqualTo("https://sqs.eu-west-1.amazonaws.com/123456789012/events");
		assertThat(destination.getQueueUrlBase()).isEqualTo("https://sqs.eu-west-1.amazonaws.com/123456789012/");
		assertThat(destination.isQueueTemplated()).isTrue();
		assertThat(destination.isHasFifoGroupId()).isTrue();
		assertThat(destination.getMessageGroupId()).isEqualTo("group-1");
		assertThat(destination.isHasFifoDeduplicationId()).isTrue();
		assertThat(destination.getMessageDeduplicationId()).isEqualTo("${eventId}");
		assertThat(destination.getStaticAttributes()).isSameAs(attributes);

		var options = ArgumentCaptor.forClass(Consumer.class);
		var request = ListQueuesRequest.builder();
		verify(client).listQueues(options.capture());
		options.getValue().accept(request);
		assertThat(request.build().maxResults()).isEqualTo(1);
	}

	@Test
	public void shouldFailWhenTheServiceCannotBeReached() {

		// arrange

		var failure = SdkClientException.create("connection refused");
		when(client.listQueues(any(Consumer.class))).thenThrow(failure);

		// act

		var thrown = catchThrowable(() -> destination.doInitialize());

		// assert

		assertThat(thrown).isSameAs(failure);
	}
}
