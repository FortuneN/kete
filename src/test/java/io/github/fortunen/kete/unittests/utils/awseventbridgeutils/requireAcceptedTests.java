package io.github.fortunen.kete.unittests.utils.awseventbridgeutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.io.IOException;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.AwsEventBridgeUtils;
import software.amazon.awssdk.services.eventbridge.model.PutEventsResponse;
import software.amazon.awssdk.services.eventbridge.model.PutEventsResultEntry;

public class requireAcceptedTests {

	private static final PutEventsResultEntry ACCEPTED = PutEventsResultEntry.builder().eventId("11710aed-b79e-4468-a20b-bb3c0c3b4860").build();

	@Test
	public void shouldAcceptAResponseWithoutFailures() {

		// arrange

		var response = PutEventsResponse.builder().failedEntryCount(0).entries(ACCEPTED).build();

		// act & assert

		assertThatCode(() -> AwsEventBridgeUtils.requireAccepted(response)).doesNotThrowAnyException();
	}

	@Test
	public void shouldAcceptAResponseWithoutACount() {

		// arrange - an emulator may leave the count out

		var response = PutEventsResponse.builder().build();

		// act & assert

		assertThatCode(() -> AwsEventBridgeUtils.requireAccepted(response)).doesNotThrowAnyException();
	}

	@Test
	public void shouldThrowWithTheReasonOfTheFailure() {

		// arrange

		var response = PutEventsResponse.builder().failedEntryCount(1).entries(PutEventsResultEntry.builder().errorCode("ThrottlingException").errorMessage("Rate exceeded").build()).build();

		// act

		var thrown = catchThrowable(() -> AwsEventBridgeUtils.requireAccepted(response));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IOException.class).hasMessage("EventBridge rejected the event : ThrottlingException : Rate exceeded").hasNoCause();
	}

	@Test
	public void shouldNameTheFirstFailureBehindAcceptedEntries() {

		// arrange

		var response = PutEventsResponse.builder().failedEntryCount(2).entries(
			ACCEPTED,
			PutEventsResultEntry.builder().errorCode("InternalFailure").errorMessage("try again").build(),
			PutEventsResultEntry.builder().errorCode("ThrottlingException").errorMessage("Rate exceeded").build()).build();

		// act

		var thrown = catchThrowable(() -> AwsEventBridgeUtils.requireAccepted(response));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IOException.class).hasMessage("EventBridge rejected the event : InternalFailure : try again");
	}

	@Test
	public void shouldThrowWithTheCountWhenNoEntryHasAReason() {

		// arrange

		var response = PutEventsResponse.builder().failedEntryCount(3).entries(ACCEPTED).build();

		// act

		var thrown = catchThrowable(() -> AwsEventBridgeUtils.requireAccepted(response));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IOException.class).hasMessage("EventBridge rejected the event : 3 failed entries");
	}

	@Test
	public void shouldThrowWithTheCountWhenThereAreNoEntries() {

		// arrange

		var response = PutEventsResponse.builder().failedEntryCount(1).build();

		// act

		var thrown = catchThrowable(() -> AwsEventBridgeUtils.requireAccepted(response));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IOException.class).hasMessage("EventBridge rejected the event : 1 failed entries");
	}

	@Test
	public void shouldThrowWhenTheResponseIsNull() {

		// act

		var thrown = catchThrowable(() -> AwsEventBridgeUtils.requireAccepted(null));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("response is required");
	}
}
