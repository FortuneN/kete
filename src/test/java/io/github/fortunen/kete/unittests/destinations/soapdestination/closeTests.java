package io.github.fortunen.kete.unittests.destinations.soapdestination;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.net.http.HttpClient;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.destinations.soap.SoapDestination;
import io.github.fortunen.kete.utils.ValidationUtils;

public class closeTests {

	private SoapDestination destination;

	@BeforeEach
	void setUp() {
		destination = new SoapDestination();
	}

	@AfterEach
	void tearDown() {
		ValidationUtils.tryClose(destination, "destination");
	}

	@Test
	public void shouldCloseHttpClient() {

		// arrange

		var httpClient = mock(HttpClient.class);
		destination.setHttpClient(httpClient);

		// act

		destination.close();

		// assert

		verify(httpClient).close();
	}

	@Test
	public void shouldHandleNullHttpClient() {

		// arrange

		destination.setHttpClient(null);

		// act & assert

		assertThatCode(() -> destination.close()).doesNotThrowAnyException();
	}
}
