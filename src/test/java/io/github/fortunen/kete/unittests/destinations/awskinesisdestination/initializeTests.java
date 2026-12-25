package io.github.fortunen.kete.unittests.destinations.awskinesisdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.function.Consumer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import io.github.fortunen.kete.destinations.awskinesis.AwsKinesisDestination;
import io.github.fortunen.kete.destinations.awskinesis.AwsKinesisDestinationConfig;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.kinesis.KinesisClient;
import software.amazon.awssdk.services.kinesis.KinesisClientBuilder;
import software.amazon.awssdk.services.kinesis.model.ListStreamsRequest;

@SuppressWarnings("unchecked")
public class initializeTests {

	private KinesisClient client;
	private AwsKinesisDestination destination;
	private AwsKinesisDestinationConfig config;

	@BeforeEach
	void setUp() {

		client = mock(KinesisClient.class);
		config = mock(AwsKinesisDestinationConfig.class);
		var clientBuilder = mock(KinesisClientBuilder.class);

		when(clientBuilder.build()).thenReturn(client);
		when(config.getKinesisClientBuilder()).thenReturn(clientBuilder);

		destination = new AwsKinesisDestination();
		destination.setConfig(config);
	}

	@Test
	public void shouldTakeOverSettingsAndCheckTheConnection() {

		// arrange

		when(config.getStream()).thenReturn("events-${realmLowerCase}");
		when(config.getPartitionKey()).thenReturn("${eventTypeLowerCase}");
		when(config.isStreamTemplated()).thenReturn(true);
		when(config.isPartitionKeyTemplated()).thenReturn(true);

		// act

		destination.doInitialize();

		// assert

		assertThat(destination.getStream()).isEqualTo("events-${realmLowerCase}");
		assertThat(destination.getPartitionKey()).isEqualTo("${eventTypeLowerCase}");
		assertThat(destination.isStreamTemplated()).isTrue();
		assertThat(destination.isPartitionKeyTemplated()).isTrue();

		var options = ArgumentCaptor.forClass(Consumer.class);
		var request = ListStreamsRequest.builder();
		verify(client).listStreams(options.capture());
		options.getValue().accept(request);
		assertThat(request.build().limit()).isEqualTo(1);
	}

	@Test
	public void shouldFailWhenTheServiceCannotBeReached() {

		// arrange

		var failure = SdkClientException.create("connection refused");
		when(client.listStreams(any(Consumer.class))).thenThrow(failure);

		// act

		var thrown = catchThrowable(() -> destination.doInitialize());

		// assert

		assertThat(thrown).isSameAs(failure);
	}
}
