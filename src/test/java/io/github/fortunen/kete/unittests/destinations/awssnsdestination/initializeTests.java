package io.github.fortunen.kete.unittests.destinations.awssnsdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.destinations.awssns.AwsSnsDestination;
import io.github.fortunen.kete.destinations.awssns.AwsSnsDestinationConfig;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.sns.SnsClientBuilder;
import software.amazon.awssdk.services.sns.model.MessageAttributeValue;

public class initializeTests {

	private SnsClient client;
	private AwsSnsDestination destination;
	private AwsSnsDestinationConfig config;

	@BeforeEach
	void setUp() {

		client = mock(SnsClient.class);
		config = mock(AwsSnsDestinationConfig.class);
		var clientBuilder = mock(SnsClientBuilder.class);

		when(clientBuilder.build()).thenReturn(client);
		when(config.getSnsClientBuilder()).thenReturn(clientBuilder);

		destination = new AwsSnsDestination();
		destination.setConfig(config);
	}

	@Test
	public void shouldTakeOverSettingsAndCheckTheConnection() {

		// arrange

		var attributes = Map.of("x-source", MessageAttributeValue.builder().dataType("String").stringValue("keycloak").build());
		when(config.getTopic()).thenReturn("events-${realmLowerCase}");
		when(config.getSubject()).thenReturn("Keycloak event");
		when(config.getTopicArn()).thenReturn("arn:aws:sns:eu-west-1:123456789012:events");
		when(config.getTopicArnPrefix()).thenReturn("arn:aws:sns:eu-west-1:123456789012:");
		when(config.isHasSubject()).thenReturn(true);
		when(config.isTopicTemplated()).thenReturn(true);
		when(config.isHasFifoGroupId()).thenReturn(true);
		when(config.getMessageGroupId()).thenReturn("group-1");
		when(config.isHasFifoDeduplicationId()).thenReturn(true);
		when(config.getMessageDeduplicationId()).thenReturn("${eventId}");
		when(config.getStaticAttributes()).thenReturn(attributes);

		// act

		destination.doInitialize();

		// assert

		assertThat(destination.getTopic()).isEqualTo("events-${realmLowerCase}");
		assertThat(destination.getSubject()).isEqualTo("Keycloak event");
		assertThat(destination.getTopicArn()).isEqualTo("arn:aws:sns:eu-west-1:123456789012:events");
		assertThat(destination.getTopicArnPrefix()).isEqualTo("arn:aws:sns:eu-west-1:123456789012:");
		assertThat(destination.isHasSubject()).isTrue();
		assertThat(destination.isTopicTemplated()).isTrue();
		assertThat(destination.isHasFifoGroupId()).isTrue();
		assertThat(destination.getMessageGroupId()).isEqualTo("group-1");
		assertThat(destination.isHasFifoDeduplicationId()).isTrue();
		assertThat(destination.getMessageDeduplicationId()).isEqualTo("${eventId}");
		assertThat(destination.getStaticAttributes()).isSameAs(attributes);
		verify(client).listTopics();
	}

	@Test
	public void shouldFailWhenTheServiceCannotBeReached() {

		// arrange

		var failure = SdkClientException.create("connection refused");
		when(client.listTopics()).thenThrow(failure);

		// act

		var thrown = catchThrowable(() -> destination.doInitialize());

		// assert

		assertThat(thrown).isSameAs(failure);
	}
}
