package io.github.fortunen.kete.unittests.utils.awsutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowable;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.AwsUtils;

public class validateFifoTests {

	@Test
	public void shouldAcceptAFifoQueueWithAMessageGroup() {

		// act & assert

		assertThatCode(() -> AwsUtils.validateFifo("queue", "events.fifo", "keycloak")).doesNotThrowAnyException();
	}

	@Test
	public void shouldAcceptATemplatedFifoTopicWithATemplatedMessageGroup() {

		// act & assert

		assertThatCode(() -> AwsUtils.validateFifo("topic", "${realmLowerCase}.fifo", "${realmLowerCase}")).doesNotThrowAnyException();
	}

	@Test
	public void shouldAcceptAStandardQueueWithoutAMessageGroup() {

		// act & assert

		assertThatCode(() -> AwsUtils.validateFifo("queue", "events", null)).doesNotThrowAnyException();
		assertThatCode(() -> AwsUtils.validateFifo("queue", "events", "")).doesNotThrowAnyException();
		assertThatCode(() -> AwsUtils.validateFifo("queue", "events", " \t")).doesNotThrowAnyException();
	}

	@Test
	public void shouldThrowWhenAStandardQueueHasAMessageGroup() {

		// act

		var thrown = catchThrowable(() -> AwsUtils.validateFifo("queue", "events", "keycloak"));

		// assert

		assertThat(thrown)
			.isExactlyInstanceOf(IllegalStateException.class)
			.hasMessage("'message-group-id' is set but queue 'events' does not end in '.fifo' — FIFO properties require a FIFO queue");
	}

	@Test
	public void shouldThrowWhenAFifoTopicHasNoMessageGroup() {

		// act

		var thrown = catchThrowable(() -> AwsUtils.validateFifo("topic", "events.fifo", ""));

		// assert

		assertThat(thrown)
			.isExactlyInstanceOf(IllegalStateException.class)
			.hasMessage("topic 'events.fifo' is a FIFO topic but 'message-group-id' is not set — FIFO topics require a message group ID");
	}

	@Test
	public void shouldThrowWhenTheMessageGroupOfAFifoQueueIsBlank() {

		// act

		var thrown = catchThrowable(() -> AwsUtils.validateFifo("queue", "events.fifo", "  "));

		// assert

		assertThat(thrown)
			.isExactlyInstanceOf(IllegalStateException.class)
			.hasMessage("queue 'events.fifo' is a FIFO queue but 'message-group-id' is not set — FIFO queues require a message group ID");
	}

	@Test
	public void shouldOnlyLookAtTheEndOfTheName() {

		// act

		var thrown = catchThrowable(() -> AwsUtils.validateFifo("queue", "events.fifo-dlq", "keycloak"));

		// assert

		assertThat(thrown)
			.isExactlyInstanceOf(IllegalStateException.class)
			.hasMessage("'message-group-id' is set but queue 'events.fifo-dlq' does not end in '.fifo' — FIFO properties require a FIFO queue");
	}

	@Test
	public void shouldNotTakeAnotherSpellingForFifo() {

		// act - AWS knows the suffix in lower case only

		var thrown = catchThrowable(() -> AwsUtils.validateFifo("queue", "events.FIFO", "keycloak"));

		// assert

		assertThat(thrown)
			.isExactlyInstanceOf(IllegalStateException.class)
			.hasMessage("'message-group-id' is set but queue 'events.FIFO' does not end in '.fifo' — FIFO properties require a FIFO queue");
	}

	@Test
	public void shouldThrowWhenTheNameIsNull() {

		// act

		var thrown = catchThrowable(() -> AwsUtils.validateFifo("queue", null, "keycloak"));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("name is required");
	}
}
