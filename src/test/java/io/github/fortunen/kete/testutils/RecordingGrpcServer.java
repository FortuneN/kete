package io.github.fortunen.kete.testutils;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import javax.net.ssl.SSLContext;

import io.grpc.HandlerRegistry;
import io.grpc.InsecureServerCredentials;
import io.grpc.Metadata;
import io.grpc.MethodDescriptor;
import io.grpc.Server;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;
import io.grpc.ServerMethodDefinition;
import io.grpc.Status;
import io.grpc.okhttp.OkHttpServerBuilder;
import io.grpc.okhttp.SslSocketFactoryServerCredentials;

// Knows every method, gives each call the same answer and keeps what it received. Without a status it never answers

public final class RecordingGrpcServer implements AutoCloseable {

	public record Call(String method, Metadata headers, byte[] request) {

		public Iterable<String> headerValues(String name) {
			return headers.getAll(Metadata.Key.of(name, Metadata.ASCII_STRING_MARSHALLER));
		}
	}

	private final Server server;
	private final Status status;
	private final byte[] response;
	private final BlockingQueue<Call> calls = new LinkedBlockingQueue<>();

	public RecordingGrpcServer(Status status, byte[] response) throws IOException {
		this(status, response, null);
	}

	public RecordingGrpcServer(Status status, byte[] response, SSLContext sslContext) throws IOException {

		var address = new InetSocketAddress(InetAddress.getLoopbackAddress(), 0);
		var credentials = sslContext == null ? InsecureServerCredentials.create() : SslSocketFactoryServerCredentials.create(sslContext.getSocketFactory());

		this.status = status;
		this.response = response;
		this.server = OkHttpServerBuilder.forPort(address, credentials).fallbackHandlerRegistry(new Methods()).build().start();
	}

	public int getPort() {
		return server.getPort();
	}

	public int getCallCount() {
		return calls.size();
	}

	// null when no call comes

	public Call takeCall() throws InterruptedException {
		return calls.poll(5, TimeUnit.SECONDS);
	}

	@Override
	public void close() throws InterruptedException {
		server.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);
	}

	private final class Methods extends HandlerRegistry {
		@Override
		public ServerMethodDefinition<?, ?> lookupMethod(String methodName, String authority) {
			return ServerMethodDefinition.create(MethodDescriptor.newBuilder(new Bytes(), new Bytes()).setType(MethodDescriptor.MethodType.UNARY).setFullMethodName(methodName).build(), new Handler());
		}
	}

	private final class Handler implements ServerCallHandler<byte[], byte[]> {
		@Override
		public ServerCall.Listener<byte[]> startCall(ServerCall<byte[], byte[]> call, Metadata headers) {

			call.request(1);

			return new ServerCall.Listener<>() {
				@Override
				public void onMessage(byte[] request) {

					calls.add(new Call(call.getMethodDescriptor().getFullMethodName(), headers, request));

					if (status == null) {
						return;
					}

					if (status.isOk()) {
						call.sendHeaders(new Metadata());
						call.sendMessage(response);
					}

					call.close(status, new Metadata());
				}
			};
		}
	}

	private static final class Bytes implements MethodDescriptor.Marshaller<byte[]> {

		@Override
		public InputStream stream(byte[] value) {
			return new ByteArrayInputStream(value);
		}

		@Override
		public byte[] parse(InputStream stream) {
			try {
				return stream.readAllBytes();
			} catch (IOException exception) {
				throw new UncheckedIOException(exception);
			}
		}
	}
}
