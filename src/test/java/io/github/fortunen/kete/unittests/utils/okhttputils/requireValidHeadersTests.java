package io.github.fortunen.kete.unittests.utils.okhttputils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.Map;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.OkHttpUtils;

public class requireValidHeadersTests {

	@Test
	public void shouldAcceptEveryHeaderThatHttpAllows() {

		// act

		var thrown = catchThrowable(() -> OkHttpUtils.requireValidHeaders(Map.of("x-source", "keycloak \"25\"; a=b", "X-Empty", "", "Authorization", "Bearer token")));

		// assert

		assertThat(thrown).isNull();
	}

	@Test
	public void shouldNameTheHeaderButNotItsValue() {

		for (var header : new String[][] { { "X-API-Key", "s\u00fcess" }, { "X-API-Key", "a\nb" }, { "X API Key", "secret" }, { "", "secret" } }) {

			// act

			var thrown = catchThrowable(() -> OkHttpUtils.requireValidHeaders(Map.of("x-source", "keycloak", header[0], header[1])));

			// assert

			assertThat(thrown).isInstanceOf(IllegalStateException.class).hasNoCause().hasMessage("the header '" + header[0] + "' cannot be sent: it has characters that HTTP does not allow");
		}
	}

	@Test
	public void shouldThrowWhenCustomHeadersNull() {

		// act

		var thrown = catchThrowable(() -> OkHttpUtils.requireValidHeaders(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("customHeaders is required");
	}
}
