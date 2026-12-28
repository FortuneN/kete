package io.github.fortunen.kete.unittests.utils.gcppubsubutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.io.IOException;
import java.time.Duration;

import org.junit.jupiter.api.Test;

import com.google.api.client.http.GenericUrl;
import com.google.api.client.http.HttpRequest;
import com.google.api.client.http.HttpRequestInitializer;
import com.google.api.client.testing.http.MockHttpTransport;
import com.google.auth.http.HttpCredentialsAdapter;
import com.google.auth.oauth2.AccessToken;
import com.google.auth.oauth2.GoogleCredentials;

import io.github.fortunen.kete.utils.GcpPubSubUtils;

public class createRequestInitializerTests {

	private static final GenericUrl URL = new GenericUrl("https://pubsub.example/v1/projects/p/topics/t");

	private HttpRequest createRequest(HttpRequestInitializer initializer) throws IOException {
		return new MockHttpTransport().createRequestFactory(initializer).buildGetRequest(URL);
	}

	private GoogleCredentials createCredentials() {
		return GoogleCredentials.create(new AccessToken("secret-token", null));
	}

	@Test
	public void shouldLeaveARequestAloneWhenNothingIsGiven() throws Exception {

		// arrange

		var untouched = createRequest(null);

		// act

		var result = createRequest(GcpPubSubUtils.createRequestInitializer(null, null));

		// assert

		assertThat(result.getConnectTimeout()).isEqualTo(untouched.getConnectTimeout());
		assertThat(result.getReadTimeout()).isEqualTo(untouched.getReadTimeout());
		assertThat(result.getWriteTimeout()).isEqualTo(untouched.getWriteTimeout());
		assertThat(result.getHeaders()).isEqualTo(untouched.getHeaders());
		assertThat(result.getInterceptor()).isNull();
		assertThat(result.getUnsuccessfulResponseHandler()).isNull();
	}

	@Test
	public void shouldLimitConnectingAndReadingToTheTimeout() throws Exception {

		// arrange

		var untouched = createRequest(null);

		// act

		var result = createRequest(GcpPubSubUtils.createRequestInitializer(null, Duration.ofSeconds(7)));

		// assert

		assertThat(result.getConnectTimeout()).isEqualTo(7000);
		assertThat(result.getReadTimeout()).isEqualTo(7000);
		assertThat(result.getWriteTimeout()).isEqualTo(untouched.getWriteTimeout());
		assertThat(result.getHeaders()).isEqualTo(untouched.getHeaders());
	}

	@Test
	public void shouldAddTheTokenAndRenewItWhenGoogleRefusesIt() throws Exception {

		// arrange

		var untouched = createRequest(null);

		// act

		var result = createRequest(GcpPubSubUtils.createRequestInitializer(createCredentials(), null));

		// assert

		assertThat(result.getHeaders().getAuthorization()).isEqualTo("Bearer secret-token");
		assertThat(result.getUnsuccessfulResponseHandler()).isInstanceOf(HttpCredentialsAdapter.class);
		assertThat(result.getConnectTimeout()).isEqualTo(untouched.getConnectTimeout());
		assertThat(result.getReadTimeout()).isEqualTo(untouched.getReadTimeout());
	}

	@Test
	public void shouldTreatEveryRequestTheSame() throws Exception {

		// arrange

		var initializer = GcpPubSubUtils.createRequestInitializer(createCredentials(), Duration.ofSeconds(7));

		for (var number = 0; number < 2; number++) {

			// act

			var result = createRequest(initializer);

			// assert

			assertThat(result.getHeaders().getAuthorization()).isEqualTo("Bearer secret-token");
			assertThat(result.getConnectTimeout()).isEqualTo(7000);
			assertThat(result.getReadTimeout()).isEqualTo(7000);
		}
	}

	@Test
	public void shouldPassOnTheExceptionWhenThereIsNoTokenToGet() {

		// arrange

		var failure = new IOException("token endpoint does not answer");
		var credentials = new GoogleCredentials() {

			private static final long serialVersionUID = 1L;

			@Override
			public AccessToken refreshAccessToken() throws IOException {
				throw failure;
			}
		};

		// act

		var thrown = catchThrowable(() -> createRequest(GcpPubSubUtils.createRequestInitializer(credentials, Duration.ofSeconds(7))));

		// assert

		assertThat(thrown).isSameAs(failure);
	}

	@Test
	public void shouldNotOverflowWithTheLongestTimeout() throws Exception {

		// act

		var result = createRequest(GcpPubSubUtils.createRequestInitializer(null, Duration.ofSeconds(Integer.MAX_VALUE)));

		// assert

		assertThat(result.getConnectTimeout()).isEqualTo(Integer.MAX_VALUE);
		assertThat(result.getReadTimeout()).isEqualTo(Integer.MAX_VALUE);
	}
}
