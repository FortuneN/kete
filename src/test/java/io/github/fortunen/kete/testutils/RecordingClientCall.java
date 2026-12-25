package io.github.fortunen.kete.testutils;

import io.grpc.ClientCall;
import io.grpc.Metadata;
import io.grpc.Status;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

// a gRPC call without a server: keeps what the client sent and answers with the given response and status

@Getter
@RequiredArgsConstructor
public class RecordingClientCall<TRequest, TResponse> extends ClientCall<TRequest, TResponse> {

	private final Status status;
	private final TResponse response;

	private Metadata headers;
	private TRequest request;
	private Listener<TResponse> listener;

	@Override
	public void start(Listener<TResponse> listener, Metadata headers) {
		this.headers = headers;
		this.listener = listener;
	}

	@Override
	public void sendMessage(TRequest request) {
		this.request = request;
	}

	@Override
	public void halfClose() {

		if (status.isOk()) {
			listener.onMessage(response);
		}

		listener.onClose(status, new Metadata());
	}

	@Override
	public void request(int numMessages) {}

	@Override
	public void cancel(String message, Throwable cause) {}

	public String header(String name) {
		return headers.get(Metadata.Key.of(name, Metadata.ASCII_STRING_MARSHALLER));
	}
}
