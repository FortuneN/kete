package io.github.fortunen.kete.unittests.utils.httpendpointutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.net.http.HttpRequest;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.nimbusds.oauth2.sdk.token.BearerAccessToken;

import io.github.fortunen.kete.OAuthMaterial;
import io.github.fortunen.kete.utils.HttpEndpointUtils;

public class addAuthenticationTests {

	private static HttpRequest.Builder createRequestBuilder() {
		return HttpRequest.newBuilder(URI.create("http://api.example/events"));
	}

	@Test
	public void shouldSendTheOauthToken() {

		// arrange

		var oauth = mock(OAuthMaterial.class);
		var requestBuilder = createRequestBuilder();
		when(oauth.getAccessToken()).thenReturn(new BearerAccessToken("token-1"));

		// act

		HttpEndpointUtils.addAuthentication(requestBuilder, oauth, null, null);

		// assert

		assertThat(requestBuilder.build().headers().map()).isEqualTo(Map.of("Authorization", List.of("Bearer token-1")));
	}

	@Test
	public void shouldPreferTheOauthTokenToTheHeader() {

		// arrange

		var oauth = mock(OAuthMaterial.class);
		var requestBuilder = createRequestBuilder();
		when(oauth.getAccessToken()).thenReturn(new BearerAccessToken("token-1"));

		// act

		HttpEndpointUtils.addAuthentication(requestBuilder, oauth, "X-API-Key", "key-1");

		// assert

		assertThat(requestBuilder.build().headers().map()).isEqualTo(Map.of("Authorization", List.of("Bearer token-1")));
	}

	@Test
	public void shouldAskForTheCurrentTokenForEachRequest() {

		// arrange

		var oauth = mock(OAuthMaterial.class);
		var first = createRequestBuilder();
		var second = createRequestBuilder();
		when(oauth.getAccessToken()).thenReturn(new BearerAccessToken("token-1"), new BearerAccessToken("token-2"));

		// act

		HttpEndpointUtils.addAuthentication(first, oauth, null, null);
		HttpEndpointUtils.addAuthentication(second, oauth, null, null);

		// assert

		assertThat(first.build().headers().allValues("Authorization")).containsExactly("Bearer token-1");
		assertThat(second.build().headers().allValues("Authorization")).containsExactly("Bearer token-2");
	}

	@Test
	public void shouldSendTheHeaderWithoutOauth() {

		// arrange

		var requestBuilder = createRequestBuilder();

		// act

		HttpEndpointUtils.addAuthentication(requestBuilder, null, "X-API-Key", "key=1 \"2\"");

		// assert

		assertThat(requestBuilder.build().headers().map()).isEqualTo(Map.of("X-API-Key", List.of("key=1 \"2\"")));
	}

	@Test
	public void shouldSendNothingWithoutAuthentication() {

		// arrange

		var requestBuilder = createRequestBuilder();

		// act

		HttpEndpointUtils.addAuthentication(requestBuilder, null, null, null);

		// assert

		assertThat(requestBuilder.build().headers().map()).isEmpty();
	}

	@Test
	public void shouldPassOnWhyThereIsNoToken() {

		// arrange

		var oauth = mock(OAuthMaterial.class);
		var requestBuilder = createRequestBuilder();
		var failure = new IllegalStateException("OAuth token request failed: invalid_client");
		when(oauth.getAccessToken()).thenThrow(failure);

		// act

		var thrown = catchThrowable(() -> HttpEndpointUtils.addAuthentication(requestBuilder, oauth, "X-API-Key", "key-1"));

		// assert

		assertThat(thrown).isSameAs(failure);
		assertThat(requestBuilder.build().headers().map()).isEmpty();
	}

	@Test
	public void shouldNotLetAKeyAddAnotherHeader() {

		// arrange

		var requestBuilder = createRequestBuilder();

		// act

		var thrown = catchThrowable(() -> HttpEndpointUtils.addAuthentication(requestBuilder, null, "X-API-Key", "key-1\r\nx-other: 1"));

		// assert

		assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
		assertThat(requestBuilder.build().headers().map()).isEmpty();
	}

	@Test
	public void shouldThrowWhenRequestBuilderNull() {

		// act

		var thrown = catchThrowable(() -> HttpEndpointUtils.addAuthentication(null, null, "X-API-Key", "key-1"));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("requestBuilder is required");
	}
}
