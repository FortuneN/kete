package io.github.fortunen.kete.testutils;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import com.google.cloud.tasks.v2.CloudTasksGrpc;
import com.google.cloud.tasks.v2.CreateTaskRequest;
import com.google.cloud.tasks.v2.GetQueueRequest;
import com.google.cloud.tasks.v2.ListQueuesRequest;
import com.google.cloud.tasks.v2.ListQueuesResponse;
import com.google.cloud.tasks.v2.Queue;
import com.google.cloud.tasks.v2.Task;

import io.github.fortunen.kete.TlsMaterial;
import io.grpc.InsecureServerCredentials;
import io.grpc.Metadata;
import io.grpc.Server;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;
import io.grpc.ServerCredentials;
import io.grpc.ServerInterceptor;
import io.grpc.Status;
import io.grpc.TlsServerCredentials;
import io.grpc.netty.shaded.io.grpc.netty.NettyServerBuilder;
import io.grpc.stub.StreamObserver;

// Stands in for Google Cloud Tasks, on 127.0.0.1: a real gRPC server that keeps every request with its headers and ends all of them with the same status

public final class FakeCloudTasks extends CloudTasksGrpc.CloudTasksImplBase implements AutoCloseable {

	private final Server server;
	private final Status status;
	private final List<Object> requests = new CopyOnWriteArrayList<>();
	private final List<Metadata> headers = new CopyOnWriteArrayList<>();

	public FakeCloudTasks(Status status) throws IOException {
		this(InsecureServerCredentials.create(), status);
	}

	public FakeCloudTasks(TlsMaterial tls, Status status) throws IOException {
		this(TlsServerCredentials.create(new ByteArrayInputStream(tls.getServerCertificatePemBytes()), new ByteArrayInputStream(tls.getServerPrivateKeyPemBytes())), status);
	}

	private FakeCloudTasks(ServerCredentials credentials, Status status) throws IOException {
		this.status = status;
		this.server = NettyServerBuilder.forAddress(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), credentials)
			.directExecutor()
			.addService(this)
			.intercept(new ServerInterceptor() {
				@Override
				public <TRequest, TResponse> ServerCall.Listener<TRequest> interceptCall(ServerCall<TRequest, TResponse> call, Metadata callHeaders, ServerCallHandler<TRequest, TResponse> next) {
					headers.add(callHeaders);
					return next.startCall(call, callHeaders);
				}
			})
			.build()
			.start();
	}

	public String getTarget() {
		return "127.0.0.1:" + server.getPort();
	}

	public List<Object> getRequests() {
		return requests;
	}

	public List<String> getHeader(String name) {
		return headers.stream().map(metadata -> metadata.get(Metadata.Key.of(name, Metadata.ASCII_STRING_MARSHALLER))).toList();
	}

	@Override
	public void getQueue(GetQueueRequest request, StreamObserver<Queue> observer) {
		answer(request, Queue.getDefaultInstance(), observer);
	}

	@Override
	public void listQueues(ListQueuesRequest request, StreamObserver<ListQueuesResponse> observer) {
		answer(request, ListQueuesResponse.getDefaultInstance(), observer);
	}

	@Override
	public void createTask(CreateTaskRequest request, StreamObserver<Task> observer) {
		answer(request, request.getTask(), observer);
	}

	private <TResponse> void answer(Object request, TResponse response, StreamObserver<TResponse> observer) {

		requests.add(request);

		if (status.isOk()) {
			observer.onNext(response);
			observer.onCompleted();
		} else {
			observer.onError(status.asRuntimeException());
		}
	}

	@Override
	public void close() {
		server.shutdownNow();
	}
}
