package io.github.fortunen.kete.unittests.utils.jwtutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nimbusds.common.contenttype.ContentType;
import com.nimbusds.oauth2.sdk.TokenRequest;
import com.nimbusds.oauth2.sdk.http.HTTPRequest;
import com.nimbusds.oauth2.sdk.http.HTTPResponse;
import io.github.fortunen.kete.utils.JwtUtils;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

public class getTokenTests {

	@Test
	public void shouldThrowWhenTokenRequestFactoryIsNull() {

		// arrange

		var holder = new JwtUtils.CachedTokenHolder();

		// act

		var thrown = catchThrowable(() -> {
			holder.getToken(null);
		});

		// assert

		assertThat(thrown)
			.isNotNull()
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("tokenRequestFactory is required");
	}

	@Test
	public void shouldCreateNewInstanceSuccessfully() {

		// act

		var holder = new JwtUtils.CachedTokenHolder();

		// assert

		assertThat(holder).isNotNull();
	}

	@Test
	public void shouldReuseTokenUntilItExpires() throws Exception {

		// arrange

		var holder = new JwtUtils.CachedTokenHolder();
		var factory = createFactory("\"expires_in\":300");

		// act

		var first = holder.getToken(factory);
		var second = holder.getToken(factory);

		// assert

		assertThat(first.getValue()).isEqualTo("token-1");
		assertThat(second).isSameAs(first);
		verify(factory, times(1)).get();
	}

	@Test
	public void shouldReuseTokenWhenTheServerGivesNoLifetime() throws Exception {

		// arrange

		var holder = new JwtUtils.CachedTokenHolder();
		var factory = createFactory("\"scope\":\"events\"");

		// act

		var first = holder.getToken(factory);
		var second = holder.getToken(factory);

		// assert

		assertThat(first.getValue()).isEqualTo("token-1");
		assertThat(second).isSameAs(first);
		verify(factory, times(1)).get();
	}

	@Test
	public void shouldRequestNewTokenThirtySecondsBeforeTheOldOneExpires() throws Exception {

		// arrange

		var factory = createFactory("\"expires_in\":300");

		// act

		var tokens = getTokensAfterSeconds(factory, 0, 269, 270);

		// assert

		assertThat(tokens).containsExactly("token-1", "token-1", "token-2");
	}

	@Test
	public void shouldTreatTheDefaultTokenLifetimeOfKeycloakLikeAnyLongerOne() throws Exception {

		// arrange

		var factory = createFactory("\"expires_in\":60");

		// act

		var tokens = getTokensAfterSeconds(factory, 0, 29, 30);

		// assert

		assertThat(tokens).containsExactly("token-1", "token-1", "token-2");
	}

	@Test
	public void shouldReuseShortLivedTokenForHalfItsLife() throws Exception {

		// arrange

		var factory = createFactory("\"expires_in\":20");

		// act

		var tokens = getTokensAfterSeconds(factory, 0, 9, 10);

		// assert

		assertThat(tokens).containsExactly("token-1", "token-1", "token-2");
	}

	@Test
	public void shouldNotRequestATokenPerEventEvenWhenTokensLiveOnlyOneSecond() throws Exception {

		// arrange

		var factory = createFactory("\"expires_in\":1");

		// act

		var tokens = getTokensAfterSeconds(factory, 0, 0, 1);

		// assert

		assertThat(tokens).containsExactly("token-1", "token-1", "token-2");
	}

	@Test
	public void shouldShareTokenWithOtherThreads() throws Exception {

		// arrange

		var holder = new JwtUtils.CachedTokenHolder();
		var factory = createFactory("\"expires_in\":300");
		var first = holder.getToken(factory);

		// act

		var second = CompletableFuture.supplyAsync(() -> holder.getToken(factory)).get(5, TimeUnit.SECONDS);

		// assert

		assertThat(second).isSameAs(first);
		verify(factory, times(1)).get();
	}

	@Test
	public void shouldLetOtherThreadsRequestATokenAfterAFailure() throws Exception {

		// arrange

		var holder = new JwtUtils.CachedTokenHolder();
		var factory = createFactory("\"expires_in\":300");
		var thrown = catchThrowable(() -> holder.getToken(() -> {
			throw new IllegalStateException("no token endpoint");
		}));

		// act

		var token = CompletableFuture.supplyAsync(() -> holder.getToken(factory)).get(5, TimeUnit.SECONDS);

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("no token endpoint");
		assertThat(token.getValue()).isEqualTo("token-1");
	}

	private static List<String> getTokensAfterSeconds(Supplier<TokenRequest> factory, long... seconds) {

		var holder = new JwtUtils.CachedTokenHolder();
		var start = Instant.parse("2026-01-01T00:00:00Z");
		var tokens = new ArrayList<String>();

		for (var second : seconds) {

			var now = start.plusSeconds(second);

			try (var instant = mockStatic(Instant.class, CALLS_REAL_METHODS)) {
				instant.when(Instant::now).thenReturn(now);
				tokens.add(holder.getToken(factory).getValue());
			}
		}

		return tokens;
	}

	@SuppressWarnings("unchecked")
	private static Supplier<TokenRequest> createFactory(String lifetime) throws IOException {

		var factory = (Supplier<TokenRequest>) mock(Supplier.class);
		var first = createTokenRequest("token-1", lifetime);
		var second = createTokenRequest("token-2", lifetime);

		when(factory.get()).thenReturn(first, second);

		return factory;
	}

	private static TokenRequest createTokenRequest(String token, String lifetime) throws IOException {

		var httpResponse = new HTTPResponse(200);
		var httpRequest = mock(HTTPRequest.class);
		var tokenRequest = mock(TokenRequest.class);

		httpResponse.setEntityContentType(ContentType.APPLICATION_JSON);
		httpResponse.setBody("{\"access_token\":\"" + token + "\",\"token_type\":\"Bearer\"," + lifetime + "}");
		when(httpRequest.send()).thenReturn(httpResponse);
		when(tokenRequest.toHTTPRequest()).thenReturn(httpRequest);

		return tokenRequest;
	}
}
