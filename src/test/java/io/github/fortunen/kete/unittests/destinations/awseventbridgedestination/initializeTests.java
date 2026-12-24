package io.github.fortunen.kete.unittests.destinations.awseventbridgedestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import io.github.fortunen.kete.destinations.awseventbridge.AwsEventBridgeDestination;
import io.github.fortunen.kete.destinations.awseventbridge.AwsEventBridgeDestinationConfig;
import software.amazon.awssdk.services.eventbridge.EventBridgeClient;
import software.amazon.awssdk.services.eventbridge.EventBridgeClientBuilder;
import software.amazon.awssdk.services.eventbridge.model.DescribeEventBusRequest;

public class initializeTests {

	private AwsEventBridgeDestination destination;
	private AwsEventBridgeDestinationConfig config;
	private EventBridgeClient eventBridgeClient;

	@BeforeEach
	void setUp() {

		var eventBridgeClientBuilder = mock(EventBridgeClientBuilder.class);
		eventBridgeClient = mock(EventBridgeClient.class);
		config = mock(AwsEventBridgeDestinationConfig.class);
		destination = new AwsEventBridgeDestination();

		when(eventBridgeClientBuilder.build()).thenReturn(eventBridgeClient);
		when(config.getEventBridgeClientBuilder()).thenReturn(eventBridgeClientBuilder);
		destination.setConfig(config);
	}

	@Test
	public void shouldVerifyEventBus() {

		// arrange

		when(config.getEventBus()).thenReturn("keycloak-events");

		// act

		destination.initialize();

		// assert

		var captor = ArgumentCaptor.forClass(DescribeEventBusRequest.class);
		verify(eventBridgeClient).describeEventBus(captor.capture());
		assertThat(captor.getValue().name()).isEqualTo("keycloak-events");
	}

	@Test
	public void shouldNotVerifyTemplatedEventBus() {

		// arrange

		when(config.getEventBus()).thenReturn("keycloak-events-${realmLowerCase}");
		when(config.isEventBusTemplated()).thenReturn(true);

		// act

		destination.initialize();

		// assert

		verify(eventBridgeClient, never()).describeEventBus(any(DescribeEventBusRequest.class));
	}

	@Test
	public void shouldNotVerifyEventBusWhenEndpointUrlIsSet() {

		// arrange

		when(config.getEventBus()).thenReturn("keycloak-events");
		when(config.getEndpointUrl()).thenReturn("http://localstack:4566");

		// act

		destination.initialize();

		// assert

		verify(eventBridgeClient, never()).describeEventBus(any(DescribeEventBusRequest.class));
	}
}
