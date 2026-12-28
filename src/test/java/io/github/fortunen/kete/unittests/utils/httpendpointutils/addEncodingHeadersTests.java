package io.github.fortunen.kete.unittests.utils.httpendpointutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.net.URI;
import java.net.http.HttpRequest;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.HttpEndpointUtils;

public class addEncodingHeadersTests {

	private static HttpRequest.Builder createRequestBuilder() {
		return HttpRequest.newBuilder(URI.create("http://api.example/events"));
	}

	@Test
	public void shouldSendBothEncodings() {

		// arrange

		var requestBuilder = createRequestBuilder();

		// act

		HttpEndpointUtils.addEncodingHeaders(requestBuilder, "gzip", "base64");

		// assert

		assertThat(requestBuilder.build().headers().map()).isEqualTo(Map.of("Content-Encoding", List.of("gzip"), "Content-Transfer-Encoding", List.of("base64")));
	}

	@Test
	public void shouldSendOnlyTheContentEncoding() {

		// arrange

		var requestBuilder = createRequestBuilder();

		// act

		HttpEndpointUtils.addEncodingHeaders(requestBuilder, "deflate", null);

		// assert

		assertThat(requestBuilder.build().headers().map()).isEqualTo(Map.of("Content-Encoding", List.of("deflate")));
	}

	@Test
	public void shouldSendOnlyTheContentTransferEncoding() {

		// arrange

		var requestBuilder = createRequestBuilder();

		// act

		HttpEndpointUtils.addEncodingHeaders(requestBuilder, null, "base64");

		// assert

		assertThat(requestBuilder.build().headers().map()).isEqualTo(Map.of("Content-Transfer-Encoding", List.of("base64")));
	}

	@Test
	public void shouldSendNothingWithoutEncodings() {

		// arrange

		var requestBuilder = createRequestBuilder();

		// act

		HttpEndpointUtils.addEncodingHeaders(requestBuilder, null, null);

		// assert

		assertThat(requestBuilder.build().headers().map()).isEmpty();
	}

	@Test
	public void shouldThrowWhenRequestBuilderNull() {

		// act

		var thrown = catchThrowable(() -> HttpEndpointUtils.addEncodingHeaders(null, null, null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("requestBuilder is required");
	}
}
