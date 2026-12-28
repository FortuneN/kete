package io.github.fortunen.kete.unittests.utils.jwtutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;

import org.junit.jupiter.api.Test;

import com.nimbusds.common.contenttype.ContentType;
import com.nimbusds.oauth2.sdk.TokenRequest;
import com.nimbusds.oauth2.sdk.http.HTTPRequest;
import com.nimbusds.oauth2.sdk.http.HTTPResponse;

import io.github.fortunen.kete.utils.JwtUtils;

public class exchangeTests {

	@Test
	public void shouldThrowWhenTokenRequestIsNull() {

		// act

		var thrown = catchThrowable(() -> {
			JwtUtils.exchange(null);
		});

		// assert

		assertThat(thrown)
			.isNotNull()
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("tokenRequest is required");
	}

	@Test
	public void shouldReturnAccessTokenFromResponse() throws Exception {

		// arrange

		var httpRequest = createHttpRequest(200, "{\"access_token\":\"token-1\",\"token_type\":\"Bearer\",\"expires_in\":300}");
		var tokenRequest = createTokenRequest(httpRequest);

		// act

		var result = JwtUtils.exchange(tokenRequest);

		// assert

		assertThat(result.getValue()).isEqualTo("token-1");
		assertThat(result.getLifetime()).isEqualTo(300);
		verify(httpRequest, never()).setConnectTimeout(anyInt());
		verify(httpRequest, never()).setReadTimeout(anyInt());
	}

	@Test
	public void shouldLimitConnectingAndReadingToTheTimeout() throws Exception {

		// arrange

		var httpRequest = createHttpRequest(200, "{\"access_token\":\"token-1\",\"token_type\":\"Bearer\"}");
		var tokenRequest = createTokenRequest(httpRequest);

		// act

		var result = JwtUtils.exchange(tokenRequest, 5);

		// assert

		assertThat(result.getValue()).isEqualTo("token-1");
		verify(httpRequest).setConnectTimeout(5000);
		verify(httpRequest).setReadTimeout(5000);
	}

	@Test
	public void shouldThrowWithTheErrorOfTheServerWhenItRefuses() throws Exception {

		// arrange

		var tokenRequest = createTokenRequest(createHttpRequest(401, "{\"error\":\"invalid_client\",\"error_description\":\"Unknown client\"}"));

		// act

		var thrown = catchThrowable(() -> JwtUtils.exchange(tokenRequest));

		// assert

		assertThat(thrown)
			.isInstanceOf(IOException.class)
			.hasMessage("OAuth token request failed: invalid_client");
	}

	@Test
	public void shouldThrowWhenTimeoutIsNegative() {

		// arrange

		var tokenRequest = mock(TokenRequest.class);

		// act

		var thrown = catchThrowable(() -> JwtUtils.exchange(tokenRequest, -1));

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("timeoutSeconds must be non-negative");
	}

	private static TokenRequest createTokenRequest(HTTPRequest httpRequest) {

		var tokenRequest = mock(TokenRequest.class);

		when(tokenRequest.toHTTPRequest()).thenReturn(httpRequest);

		return tokenRequest;
	}

	private static HTTPRequest createHttpRequest(int statusCode, String body) throws IOException {

		var httpResponse = new HTTPResponse(statusCode);
		var httpRequest = mock(HTTPRequest.class);

		httpResponse.setEntityContentType(ContentType.APPLICATION_JSON);
		httpResponse.setBody(body);
		when(httpRequest.send()).thenReturn(httpResponse);

		return httpRequest;
	}

	@Test
	public void shouldNotOverflowWithTheLongestTimeout() throws Exception {

		// arrange

		var httpRequest = createHttpRequest(200, "{\"access_token\":\"token-1\",\"token_type\":\"Bearer\"}");

		// act

		JwtUtils.exchange(createTokenRequest(httpRequest), Integer.MAX_VALUE);

		// assert

		verify(httpRequest).setConnectTimeout(Integer.MAX_VALUE);
		verify(httpRequest).setReadTimeout(Integer.MAX_VALUE);
	}
}
