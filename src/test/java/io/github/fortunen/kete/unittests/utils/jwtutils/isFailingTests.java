package io.github.fortunen.kete.unittests.utils.jwtutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;

import com.nimbusds.oauth2.sdk.TokenRequest;
import com.nimbusds.oauth2.sdk.token.BearerAccessToken;

import io.github.fortunen.kete.utils.JwtUtils;

public class isFailingTests {

	@Test
	public void shouldNotBeFailingBeforeTheFirstRequest() {

		// arrange

		var holder = new JwtUtils.CachedTokenHolder();

		// act

		var failing = holder.isFailing();

		// assert

		assertThat(failing).isFalse();
	}

	@Test
	public void shouldBeFailingAfterARefusedRequestUntilATokenArrives() {

		// arrange

		var holder = new JwtUtils.CachedTokenHolder();
		var tokenRequest = mock(TokenRequest.class);

		try (var jwtUtils = mockStatic(JwtUtils.class)) {

			jwtUtils.when(() -> JwtUtils.exchange(any(), anyInt()))
				.thenAnswer(invocation -> { throw new IOException("OAuth token request failed: invalid_client"); })
				.thenReturn(new BearerAccessToken("token-value"));

			// act

			var thrown = catchThrowable(() -> holder.getToken(() -> tokenRequest));
			var failingAfterRefusal = holder.isFailing();
			holder.getToken(() -> tokenRequest);
			var failingAfterToken = holder.isFailing();

			// assert

			assertThat(thrown).isInstanceOf(IOException.class).hasMessage("OAuth token request failed: invalid_client");
			assertThat(failingAfterRefusal).isTrue();
			assertThat(failingAfterToken).isFalse();
		}
	}

	@Test
	public void shouldNotBeFailingWhileAHealthyTokenIsBeingRenewed() {

		// arrange

		var holder = new JwtUtils.CachedTokenHolder();
		var tokenRequest = mock(TokenRequest.class);
		var failingDuringRequest = new AtomicBoolean();

		try (var jwtUtils = mockStatic(JwtUtils.class)) {

			jwtUtils.when(() -> JwtUtils.exchange(any(), anyInt())).thenAnswer(invocation -> {
				failingDuringRequest.set(holder.isFailing());
				return new BearerAccessToken("token-value");
			});

			// act

			holder.getToken(() -> tokenRequest);
		}

		// assert

		assertThat(failingDuringRequest).isFalse();
	}
}
