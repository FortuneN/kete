package io.github.fortunen.kete.unittests.destinations.azureeventgriddestination;

import static org.assertj.core.api.Assertions.assertThatCode;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.destinations.azureeventgrid.AzureEventGridDestination;
import io.github.fortunen.kete.utils.ValidationUtils;

public class closeTests {

	private AzureEventGridDestination destination;

	@BeforeEach
	void setUp() {
		destination = new AzureEventGridDestination();
	}

	@AfterEach
	void tearDown() {
		ValidationUtils.tryClose(destination, "destination");
	}

	@Test
	public void shouldHandleCloseGracefully() {

		// act & assert

		assertThatCode(() -> destination.close()).doesNotThrowAnyException();
	}
}
