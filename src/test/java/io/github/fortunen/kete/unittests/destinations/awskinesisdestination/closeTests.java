package io.github.fortunen.kete.unittests.destinations.awskinesisdestination;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.destinations.awskinesis.AwsKinesisDestination;
import io.github.fortunen.kete.utils.ValidationUtils;
import software.amazon.awssdk.services.kinesis.KinesisClient;

public class closeTests {

	private AwsKinesisDestination destination;

	@BeforeEach
	void setUp() {
		destination = new AwsKinesisDestination();
	}

	@AfterEach
	void tearDown() {
		ValidationUtils.tryClose(destination, "destination");
	}

	@Test
	public void shouldCloseKinesisClient() {

		// arrange

		var kinesisClient = mock(KinesisClient.class);
		destination.setKinesisClient(kinesisClient);

		// act

		destination.close();

		// assert

		verify(kinesisClient).close();
	}

	@Test
	public void shouldHandleNullKinesisClient() {

		// arrange

		destination.setKinesisClient(null);

		// act & assert

		assertThatCode(() -> destination.close()).doesNotThrowAnyException();
	}
}
