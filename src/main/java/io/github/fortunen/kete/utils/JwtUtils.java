package io.github.fortunen.kete.utils;

import java.io.IOException;
import java.time.Instant;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

import com.nimbusds.oauth2.sdk.TokenRequest;
import com.nimbusds.oauth2.sdk.TokenResponse;
import com.nimbusds.oauth2.sdk.token.AccessToken;

import lombok.Getter;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public final class JwtUtils {

	public static final long TOKEN_REFRESH_BUFFER_SECONDS = 30;
	public static final long DEFAULT_TOKEN_LIFETIME_SECONDS = 3600;

	private JwtUtils() {}

	public static AccessToken exchange(TokenRequest tokenRequest) {
		return exchange(tokenRequest, 0);
	}

	@SneakyThrows
	public static AccessToken exchange(TokenRequest tokenRequest, int timeoutSeconds) {

		ValidationUtils.requireNonNull(tokenRequest, "tokenRequest is required");
		ValidationUtils.requireNonNegative(timeoutSeconds, "timeoutSeconds must be non-negative");

		var httpRequest = tokenRequest.toHTTPRequest();

		if (timeoutSeconds > 0) {
			var timeoutMillis = (int) TimeUnit.SECONDS.toMillis(timeoutSeconds);
			httpRequest.setConnectTimeout(timeoutMillis);
			httpRequest.setReadTimeout(timeoutMillis);
		}

		var tokenResponse = TokenResponse.parse(httpRequest.send());

		ValidationUtils.requireTrue(tokenResponse.indicatesSuccess(), () -> new IOException("OAuth token request failed: " + tokenResponse.toErrorResponse().getErrorObject()));

		return tokenResponse.toSuccessResponse().getTokens().getAccessToken();
	}

	public static class CachedTokenHolder {

		private Instant tokenExpiryTime;
		private AccessToken cachedAccessToken;

		@Getter
		private volatile boolean failing; // the last token request brought no token

		private final ReentrantLock lock = new ReentrantLock();

		public AccessToken getToken(Supplier<TokenRequest> tokenRequestFactory) {
			return getToken(0, tokenRequestFactory);
		}

		@SneakyThrows
		public AccessToken getToken(int timeoutSeconds, Supplier<TokenRequest> tokenRequestFactory) {

			ValidationUtils.requireNonNull(tokenRequestFactory, "tokenRequestFactory is required");

			lock.lock();

			try {

				// return cached

				if (ValidationUtils.isNotNull(cachedAccessToken) && ValidationUtils.isNotNull(tokenExpiryTime) && Instant.now().isBefore(tokenExpiryTime)) {
					return cachedAccessToken;
				}

				// fetch new

				cachedAccessToken = requestToken(timeoutSeconds, tokenRequestFactory);

				// a short-lived token is reused for half its life: one token request per event would never end when the events are the logins those requests cause

				var lifetimeSeconds = cachedAccessToken.getLifetime() > 0 ? cachedAccessToken.getLifetime() : DEFAULT_TOKEN_LIFETIME_SECONDS;
				var refreshBufferSeconds = Math.min(TOKEN_REFRESH_BUFFER_SECONDS, lifetimeSeconds / 2);

				tokenExpiryTime = Instant.now().plusSeconds(lifetimeSeconds - refreshBufferSeconds);

				return cachedAccessToken;

			} finally {
				lock.unlock();
			}
		}

		private AccessToken requestToken(int timeoutSeconds, Supplier<TokenRequest> tokenRequestFactory) {

			var received = false;

			try {

				var token = exchange(tokenRequestFactory.get(), timeoutSeconds);

				received = true;

				return token;

			} finally {
				failing = !received;
			}
		}
	}
}
