package io.github.fortunen.kete.unittests.utils.httpendpointutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.net.URI;
import java.net.http.HttpRequest;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.HttpEndpointUtils;

public class addHeadersTests {

	private static final byte[] BODY = new byte[0];

	private static HttpRequest.Builder createRequestBuilder() {
		return HttpRequest.newBuilder(URI.create("http://api.example/events"));
	}

	private static EventMessage createMessage(String kind, String eventType) {
		return new EventMessage("my-realm", "evt-001", BODY, eventType, "application/json", "USER", kind, "CREATE", Constants.SUCCESS);
	}

	@Test
	public void shouldSendTheEventHeadersAndTheContentType() {

		// arrange

		var requestBuilder = createRequestBuilder();

		// act

		HttpEndpointUtils.addHeaders(requestBuilder, Set.of(), createMessage("ADMIN_EVENT", "USER_CREATE"), "application/json");

		// assert

		assertThat(requestBuilder.build().headers().map()).isEqualTo(Map.of(
			"x-eventkind", List.of("ADMIN_EVENT"),
			"x-eventtype", List.of("USER_CREATE"),
			"Content-Type", List.of("application/json")));
	}

	@Test
	public void shouldSendTheGivenContentTypeInsteadOfThatOfTheEvent() {

		// arrange

		var requestBuilder = createRequestBuilder();

		// act

		HttpEndpointUtils.addHeaders(requestBuilder, Set.of(), createMessage("EVENT", "LOGIN"), "text/xml; charset=utf-8");

		// assert

		assertThat(requestBuilder.build().headers().allValues("Content-Type")).containsExactly("text/xml; charset=utf-8");
	}

	@Test
	public void shouldSendTheCustomHeaders() {

		// arrange

		var requestBuilder = createRequestBuilder();
		var customHeaders = Set.of(Map.entry("x-source", "keycloak \"25\"; a=b"), Map.entry("X-Empty", ""));

		// act

		HttpEndpointUtils.addHeaders(requestBuilder, customHeaders, createMessage("EVENT", "LOGIN"), "application/json");

		// assert

		assertThat(requestBuilder.build().headers().map()).isEqualTo(Map.of(
			"x-source", List.of("keycloak \"25\"; a=b"),
			"X-Empty", List.of(""),
			"x-eventkind", List.of("EVENT"),
			"x-eventtype", List.of("LOGIN"),
			"Content-Type", List.of("application/json")));
	}

	@Test
	public void shouldSendEveryValueOfAHeaderThatIsWrittenInTwoWays() {

		// arrange

		var requestBuilder = createRequestBuilder();
		var customHeaders = new LinkedHashSet<>(List.of(Map.entry("X-Source", "1"), Map.entry("x-source", "2")));

		// act

		HttpEndpointUtils.addHeaders(requestBuilder, customHeaders, createMessage("EVENT", "LOGIN"), "application/json");

		// assert

		assertThat(requestBuilder.build().headers().allValues("X-SOURCE")).containsExactly("1", "2");
	}

	@Test
	public void shouldKeepTheHeadersThatAreAlreadyThere() {

		// arrange

		var requestBuilder = createRequestBuilder().header("Authorization", "Basic YTpi");

		// act

		HttpEndpointUtils.addHeaders(requestBuilder, Set.of(), createMessage("EVENT", "LOGIN"), "application/json");

		// assert

		assertThat(requestBuilder.build().headers().allValues("Authorization")).containsExactly("Basic YTpi");
	}

	@Test
	public void shouldNotLetAValueAddAnotherHeader() {

		// arrange

		var requestBuilder = createRequestBuilder();
		var customHeaders = Set.of(Map.entry("x-source", "a\r\nx-other: b"));

		// act

		var thrown = catchThrowable(() -> HttpEndpointUtils.addHeaders(requestBuilder, customHeaders, createMessage("EVENT", "LOGIN"), "application/json"));

		// assert

		assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
		assertThat(requestBuilder.build().headers().map()).isEmpty();
	}

	@Test
	public void shouldThrowWhenRequestBuilderNull() {

		// act

		var thrown = catchThrowable(() -> HttpEndpointUtils.addHeaders(null, Set.of(), createMessage("EVENT", "LOGIN"), "application/json"));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("requestBuilder is required");
	}

	@Test
	public void shouldThrowWhenCustomHeadersNull() {

		// act

		var thrown = catchThrowable(() -> HttpEndpointUtils.addHeaders(createRequestBuilder(), null, createMessage("EVENT", "LOGIN"), "application/json"));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("customHeaders is required");
	}

	@Test
	public void shouldThrowWhenMessageNull() {

		// act

		var thrown = catchThrowable(() -> HttpEndpointUtils.addHeaders(createRequestBuilder(), Set.of(), null, "application/json"));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("message is required");
	}

	@Test
	public void shouldThrowWhenContentTypeNull() {

		// act

		var thrown = catchThrowable(() -> HttpEndpointUtils.addHeaders(createRequestBuilder(), Set.of(), createMessage("EVENT", "LOGIN"), null));

		// assert

		assertThat(thrown).isInstanceOf(NullPointerException.class);
	}
}
