package io.github.fortunen.kete.unittests.destinations.awseventbridgedestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.destinations.awseventbridge.AwsEventBridgeDestination;
import io.github.fortunen.kete.destinations.awseventbridge.AwsEventBridgeDestinationConfig;
import io.github.fortunen.kete.utils.ValidationUtils;
import software.amazon.awssdk.services.eventbridge.EventBridgeClient;
import software.amazon.awssdk.services.eventbridge.model.PutEventsRequest;
import software.amazon.awssdk.services.eventbridge.model.PutEventsResponse;
import software.amazon.awssdk.services.eventbridge.model.PutEventsResultEntry;

public class sendTests {

	private AwsEventBridgeDestination destination;

	@BeforeEach
	void setUp() {
		destination = new AwsEventBridgeDestination();
	}

	@AfterEach
	void tearDown() {
		ValidationUtils.tryClose(destination, "destination");
	}

	@Test
	public void shouldPutEventsWithCorrectFields() {

		// arrange

		var eventBridgeClient = mock(EventBridgeClient.class);
		when(eventBridgeClient.putEvents(any(PutEventsRequest.class))).thenReturn(PutEventsResponse.builder().failedEntryCount(0).build());
		destination.setConfig(mock(AwsEventBridgeDestinationConfig.class));
		destination.setEventBridgeClient(eventBridgeClient);
		destination.setEventBus("my-bus");
		destination.setSource("kete");
		destination.setDetailType("keycloak-event");
		destination.setEventBusTemplated(false);
		destination.setSourceTemplated(false);
		destination.setDetailTypeTemplated(false);

		var body = "{\"key\":\"value\"}".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("test-realm", "evt-001", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		destination.doSend(message);

		// assert

		var captor = ArgumentCaptor.forClass(PutEventsRequest.class);
		verify(eventBridgeClient).putEvents(captor.capture());
		var request = captor.getValue();
		assertThat(request.entries()).hasSize(1);
		var entry = request.entries().get(0);
		assertThat(entry.eventBusName()).isEqualTo("my-bus");
		assertThat(entry.source()).isEqualTo("kete");
		assertThat(entry.detailType()).isEqualTo("keycloak-event");
		assertThat(entry.detail()).isEqualTo("{\"key\":\"value\"}");
	}

	@Test
	public void shouldThrowWhenEventBridgeReportsFailedEntry() {

		// arrange

		var eventBridgeClient = mock(EventBridgeClient.class);
		when(eventBridgeClient.putEvents(any(PutEventsRequest.class))).thenReturn(PutEventsResponse.builder()
			.failedEntryCount(1)
			.entries(PutEventsResultEntry.builder().errorCode("ThrottlingException").errorMessage("Rate exceeded").build())
			.build());
		destination.setConfig(mock(AwsEventBridgeDestinationConfig.class));
		destination.setEventBridgeClient(eventBridgeClient);
		destination.setEventBus("my-bus");
		destination.setSource("kete");
		destination.setDetailType("keycloak-event");
		destination.setEventBusTemplated(false);
		destination.setSourceTemplated(false);
		destination.setDetailTypeTemplated(false);

		var body = "{}".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("test-realm", "evt-001", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		var thrown = catchThrowable(() -> destination.doSend(message));

		// assert

		assertThat(thrown)
			.isInstanceOf(IOException.class)
			.hasMessage("EventBridge rejected the event : ThrottlingException : Rate exceeded");
	}

	@Test
	public void shouldPutEventsWithTemplatedEventBus() {

		// arrange

		var eventBridgeClient = mock(EventBridgeClient.class);
		when(eventBridgeClient.putEvents(any(PutEventsRequest.class))).thenReturn(PutEventsResponse.builder().failedEntryCount(0).build());
		destination.setConfig(mock(AwsEventBridgeDestinationConfig.class));
		destination.setEventBridgeClient(eventBridgeClient);
		destination.setEventBus("bus-${realmLowerCase}");
		destination.setSource("kete");
		destination.setDetailType("keycloak-event");
		destination.setEventBusTemplated(true);
		destination.setSourceTemplated(false);
		destination.setDetailTypeTemplated(false);

		var body = "test-body".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("my-realm", "evt-002", body, "LOGOUT", "application/json", null, Constants.EVENT, null, null);

		// act

		destination.doSend(message);

		// assert

		var captor = ArgumentCaptor.forClass(PutEventsRequest.class);
		verify(eventBridgeClient).putEvents(captor.capture());
		var entry = captor.getValue().entries().get(0);
		assertThat(entry.eventBusName()).isEqualTo("bus-my-realm");
	}

	@Test
	public void shouldRejectNullMessage() {

		// act

		var thrown = catchThrowable(() -> destination.doSend(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class);
	}

	@Test
	public void shouldPutEventsWithTemplatedSourceAndDetailType() {

		// arrange

		var eventBridgeClient = mock(EventBridgeClient.class);
		when(eventBridgeClient.putEvents(any(PutEventsRequest.class))).thenReturn(PutEventsResponse.builder().failedEntryCount(0).build());
		destination.setConfig(mock(AwsEventBridgeDestinationConfig.class));
		destination.setEventBridgeClient(eventBridgeClient);
		destination.setEventBus("my-bus");
		destination.setSource("keycloak.${realmLowerCase}");
		destination.setDetailType("keycloak-${eventTypeLowerCase}");
		destination.setEventBusTemplated(false);
		destination.setSourceTemplated(true);
		destination.setDetailTypeTemplated(true);

		var body = "{}".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("my-realm", "evt-003", body, "LOGOUT", "application/json", null, Constants.EVENT, null, null);

		// act

		destination.doSend(message);

		// assert

		var captor = ArgumentCaptor.forClass(PutEventsRequest.class);
		verify(eventBridgeClient).putEvents(captor.capture());
		var entry = captor.getValue().entries().get(0);
		assertThat(entry.source()).isEqualTo("keycloak.my-realm");
		assertThat(entry.detailType()).isEqualTo("keycloak-logout");
	}

	@Test
	public void shouldReportTheFailedEntryAndNotAnAcceptedOne() {

		// arrange

		var eventBridgeClient = mock(EventBridgeClient.class);
		when(eventBridgeClient.putEvents(any(PutEventsRequest.class))).thenReturn(PutEventsResponse.builder()
			.failedEntryCount(1)
			.entries(
				PutEventsResultEntry.builder().eventId("accepted").build(),
				PutEventsResultEntry.builder().errorCode("InternalFailure").errorMessage("Try again").build())
			.build());
		destination.setConfig(mock(AwsEventBridgeDestinationConfig.class));
		destination.setEventBridgeClient(eventBridgeClient);
		destination.setEventBus("my-bus");
		destination.setSource("kete");
		destination.setDetailType("keycloak-event");
		destination.setEventBusTemplated(false);
		destination.setSourceTemplated(false);
		destination.setDetailTypeTemplated(false);

		var body = "{}".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("test-realm", "evt-004", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		var thrown = catchThrowable(() -> destination.doSend(message));

		// assert

		assertThat(thrown).isInstanceOf(IOException.class).hasMessage("EventBridge rejected the event : InternalFailure : Try again");
	}
}
