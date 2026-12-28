package io.github.fortunen.kete.unittests.utils.httpendpointutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.net.URI;
import java.time.Duration;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.HttpEndpointUtils;

public class createRequestBuilderTests {

	private static final Duration TIMEOUT = Duration.ofSeconds(7);

	@Test
	public void shouldCreateARequestForTheUriWithItsTimeout() {

		// act

		var request = HttpEndpointUtils.createRequestBuilder("https://api.example:8443/a%20b/events?x=1&y=%26", TIMEOUT).build();

		// assert

		assertThat(request.uri()).isEqualTo(URI.create("https://api.example:8443/a%20b/events?x=1&y=%26"));
		assertThat(request.timeout()).hasValue(TIMEOUT);
		assertThat(request.method()).isEqualTo("GET");
		assertThat(request.headers().map()).isEmpty();
	}

	@Test
	public void shouldCreateAnotherBuilderForEachRequest() {

		// arrange

		var first = HttpEndpointUtils.createRequestBuilder("http://api.example/", TIMEOUT).header("x-first", "1");

		// act

		var second = HttpEndpointUtils.createRequestBuilder("http://api.example/", TIMEOUT);

		// assert

		assertThat(second).isNotSameAs(first);
		assertThat(second.build().headers().map()).isEmpty();
	}

	@Test
	public void shouldThrowWhenUriNull() {

		// act

		var thrown = catchThrowable(() -> HttpEndpointUtils.createRequestBuilder(null, TIMEOUT));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("uri is required");
	}

	@Test
	public void shouldRejectTextThatIsNoHttpUri() {

		for (var uri : new String[] { "", " ", "api.example/events", "ftp://api.example/events", "http:///events", "http://api.example/a b", "http://api.example/a\r\nb", "http://api.example/${realmLowerCase}" }) {

			// act

			var thrown = catchThrowable(() -> HttpEndpointUtils.createRequestBuilder(uri, TIMEOUT));

			// assert

			assertThat(thrown).as(uri).isInstanceOf(IllegalArgumentException.class);
		}
	}

	@Test
	public void shouldRejectATimeoutThatIsNotPositive() {

		for (var timeout : new Duration[] { Duration.ZERO, Duration.ofSeconds(-1) }) {

			// act

			var thrown = catchThrowable(() -> HttpEndpointUtils.createRequestBuilder("http://api.example/", timeout));

			// assert

			assertThat(thrown).as(timeout.toString()).isInstanceOf(IllegalArgumentException.class);
		}
	}

	@Test
	public void shouldThrowWhenTimeoutNull() {

		// act

		var thrown = catchThrowable(() -> HttpEndpointUtils.createRequestBuilder("http://api.example/", null));

		// assert

		assertThat(thrown).isInstanceOf(NullPointerException.class);
	}
}
