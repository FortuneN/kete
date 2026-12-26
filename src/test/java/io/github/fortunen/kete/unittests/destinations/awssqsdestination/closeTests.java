package io.github.fortunen.kete.unittests.destinations.awssqsdestination;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.destinations.awssqs.AwsSqsDestination;
import io.github.fortunen.kete.utils.ValidationUtils;
import software.amazon.awssdk.services.sqs.SqsClient;

public class closeTests {

	private AwsSqsDestination destination;

	@BeforeEach
	void setUp() {
		destination = new AwsSqsDestination();
	}

	@AfterEach
	void tearDown() {
		ValidationUtils.tryClose(destination, "destination");
	}

	@Test
	public void shouldCloseSqsClient() {

		// arrange

		var sqsClient = mock(SqsClient.class);
		destination.setSqsClient(sqsClient);

		// act

		destination.close();

		// assert

		verify(sqsClient).close();
	}

	@Test
	public void shouldHandleNullSqsClient() {

		// arrange

		destination.setSqsClient(null);

		// act & assert

		assertThatCode(() -> destination.close()).doesNotThrowAnyException();
	}
}
