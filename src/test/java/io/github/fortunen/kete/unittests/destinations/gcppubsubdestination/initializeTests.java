package io.github.fortunen.kete.unittests.destinations.gcppubsubdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Duration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.google.api.client.http.HttpResponseException;
import com.google.api.client.testing.http.MockHttpTransport;
import com.google.api.client.testing.http.MockLowLevelHttpRequest;
import com.google.api.client.testing.http.MockLowLevelHttpResponse;
import com.google.auth.oauth2.AccessToken;
import com.google.auth.oauth2.GoogleCredentials;

import io.github.fortunen.kete.destinations.gcppubsub.GcpPubSubDestination;
import io.github.fortunen.kete.destinations.gcppubsub.GcpPubSubDestinationConfig;

public class initializeTests {

	private int readTimeout;
	private int connectTimeout;
	private MockLowLevelHttpRequest request;
	private GcpPubSubDestination destination;
	private GcpPubSubDestinationConfig config;

	@BeforeEach
	void setUp() {

		request = new MockLowLevelHttpRequest() {
			@Override
			public void setTimeout(int connectTimeout, int readTimeout) {
				initializeTests.this.readTimeout = readTimeout;
				initializeTests.this.connectTimeout = connectTimeout;
			}
		};

		config = mock(GcpPubSubDestinationConfig.class);

		when(config.getTopic()).thenReturn("keycloak-events");
		when(config.getProject()).thenReturn("my-project");
		when(config.getUrl()).thenReturn("https://pubsub.example");
		when(config.getTimeout()).thenReturn(Duration.ofSeconds(7));
		when(config.getPublishTopicPrefix()).thenReturn("projects/my-project/topics/");

		destination = new GcpPubSubDestination();
		destination.setConfig(config);

		answer(200);
	}

	private void answer(int statusCode) {

		request.setResponse(new MockLowLevelHttpResponse().setStatusCode(statusCode).setContentType("application/json").setContent("{}"));

		when(config.getHttpTransport()).thenReturn(new MockHttpTransport() {
			@Override
			public MockLowLevelHttpRequest buildRequest(String method, String url) {
				return request.setUrl(url);
			}
		});
	}

	@Test
	public void shouldVerifyFixedTopic() {

		// act

		destination.doInitialize();

		// assert

		assertThat(request.getUrl()).isEqualTo("https://pubsub.example/v1/projects/my-project/topics/keycloak-events");
	}

	@Test
	public void shouldVerifyProjectWhenTopicIsTemplated() {

		// arrange

		when(config.isTopicTemplated()).thenReturn(true);
		when(config.getTopic()).thenReturn("events-${realmLowerCase}");

		// act

		destination.doInitialize();

		// assert

		assertThat(request.getUrl()).isEqualTo("https://pubsub.example/v1/projects/my-project/topics?pageSize=1");
	}

	@Test
	public void shouldSendCredentialsWithRequests() {

		// arrange

		when(config.getCredentials()).thenReturn(GoogleCredentials.create(new AccessToken("secret-token", null)));

		// act

		destination.doInitialize();

		// assert

		assertThat(request.getFirstHeaderValue("authorization")).isEqualTo("Bearer secret-token");
	}

	@Test
	public void shouldNotSendAuthorizationWithoutCredentials() {

		// act

		destination.doInitialize();

		// assert

		assertThat(request.getFirstHeaderValue("authorization")).isNull();
	}

	@Test
	public void shouldApplyConfiguredTimeout() {

		// arrange

		when(config.isHasTimeoutSeconds()).thenReturn(true);

		// act

		destination.doInitialize();

		// assert

		assertThat(connectTimeout).isEqualTo(7000);
		assertThat(readTimeout).isEqualTo(7000);
	}

	@Test
	public void shouldKeepClientTimeoutsWhenNotConfigured() throws Exception {

		// arrange

		var clientDefault = new MockHttpTransport().createRequestFactory().buildRequest("GET", null, null);

		// act

		destination.doInitialize();

		// assert

		assertThat(connectTimeout).isEqualTo(clientDefault.getConnectTimeout());
		assertThat(readTimeout).isEqualTo(clientDefault.getReadTimeout());
	}

	@Test
	public void shouldAcceptMissingReadPermission() {

		// arrange

		answer(403);

		// act

		var thrown = catchThrowable(() -> destination.doInitialize());

		// assert

		assertThat(thrown).isNull();
	}

	@Test
	public void shouldFailWhenTopicDoesNotExist() {

		// arrange

		answer(404);

		// act

		var thrown = catchThrowable(() -> destination.doInitialize());

		// assert

		assertThat(thrown).isInstanceOfSatisfying(HttpResponseException.class, exception -> assertThat(exception.getStatusCode()).isEqualTo(404));
	}
}
