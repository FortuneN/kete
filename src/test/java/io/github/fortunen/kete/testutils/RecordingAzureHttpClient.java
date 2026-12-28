package io.github.fortunen.kete.testutils;

import java.nio.ByteBuffer;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import com.azure.core.http.HttpClient;
import com.azure.core.http.HttpHeaderName;
import com.azure.core.http.HttpHeaders;
import com.azure.core.http.HttpRequest;
import com.azure.core.http.HttpResponse;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

// The Azure SDK without a network: keeps every request of a client and gives all of them the same answer

@Getter
@RequiredArgsConstructor
public final class RecordingAzureHttpClient implements HttpClient {

	private final int status;
	private final String answer;
	private final List<HttpRequest> requests = new CopyOnWriteArrayList<>();

	@Override
	public Mono<HttpResponse> send(HttpRequest request) {
		requests.add(request);
		return Mono.just(new Answer(request));
	}

	public String getBody(int index) {

		var body = requests.get(index).getBodyAsBinaryData();

		return body == null ? "" : body.toString();
	}

	private final class Answer extends HttpResponse {

		private Answer(HttpRequest request) {
			super(request);
		}

		@Override
		public int getStatusCode() {
			return status;
		}

		@Override
		@Deprecated
		public String getHeaderValue(String name) {
			return getHeaders().getValue(HttpHeaderName.fromString(name));
		}

		@Override
		public HttpHeaders getHeaders() {
			return new HttpHeaders().set(HttpHeaderName.CONTENT_TYPE, "application/xml");
		}

		@Override
		public Flux<ByteBuffer> getBody() {
			return Flux.just(ByteBuffer.wrap(answer.getBytes(StandardCharsets.UTF_8)));
		}

		@Override
		public Mono<byte[]> getBodyAsByteArray() {
			return Mono.just(answer.getBytes(StandardCharsets.UTF_8));
		}

		@Override
		public Mono<String> getBodyAsString() {
			return Mono.just(answer);
		}

		@Override
		public Mono<String> getBodyAsString(Charset charset) {
			return Mono.just(answer);
		}
	}
}
