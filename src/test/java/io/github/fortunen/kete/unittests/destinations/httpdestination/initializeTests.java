package io.github.fortunen.kete.unittests.destinations.httpdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.time.Duration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import io.github.fortunen.kete.destinations.http.HttpDestination;
import io.github.fortunen.kete.destinations.http.HttpDestinationConfig;

public class initializeTests {

	private HttpClient httpClient;
	private HttpDestination destination;
	private HttpDestinationConfig config;

	@BeforeEach
	void setUp() {

		httpClient = mock(HttpClient.class);
		config = mock(HttpDestinationConfig.class);

		var clientBuilder = mock(HttpClient.Builder.class);

		when(config.getPort()).thenReturn(8443);
		when(config.getScheme()).thenReturn("https");
		when(config.getHost()).thenReturn("example.com");
		when(clientBuilder.build()).thenReturn(httpClient);
		when(config.getClientBuilder()).thenReturn(clientBuilder);
		when(config.getTimeout()).thenReturn(Duration.ofSeconds(5));

		destination = new HttpDestination();
		destination.setConfig(config);
	}

	@Test
	public void shouldContactTheServerWithoutCallingTheEndpoint() throws Exception {

		// arrange

		when(config.getUrl()).thenReturn("https://example.com:8443/webhook");

		// act

		destination.doInitialize();

		// assert

		var request = ArgumentCaptor.forClass(HttpRequest.class);
		verify(httpClient).send(request.capture(), any());
		assertThat(request.getValue().method()).isEqualTo("GET");
		assertThat(request.getValue().timeout()).contains(Duration.ofSeconds(5));
		assertThat(request.getValue().uri()).isEqualTo(URI.create("https://example.com:8443"));
	}

	@Test
	public void shouldFailWhenTheServerCannotBeReached() throws Exception {

		// arrange

		when(httpClient.send(any(), any())).thenThrow(new ConnectException("refused"));

		// act

		var thrown = catchThrowable(() -> destination.doInitialize());

		// assert

		assertThat(thrown).isInstanceOf(ConnectException.class).hasMessage("refused");
	}

	@Test
	public void shouldNotContactAnyServerWhenTheUrlIsTemplated() {

		// arrange

		when(config.isUrlTemplated()).thenReturn(true);

		// act

		destination.doInitialize();

		// assert

		assertThat(destination.getHttpClient()).isSameAs(httpClient);
		verifyNoInteractions(httpClient);
	}
}
