package io.github.fortunen.kete.utils;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.TlsMaterial;
import io.grpc.CallOptions;
import io.grpc.Channel;
import io.grpc.ClientInterceptors;
import io.grpc.ManagedChannel;
import io.grpc.Metadata;
import io.grpc.MethodDescriptor;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.okhttp.OkHttpChannelBuilder;
import io.grpc.stub.ClientCalls;
import io.grpc.stub.MetadataUtils;
import lombok.SneakyThrows;

public final class GrpcUtils {

	private GrpcUtils() {}

	public static final int CLOSE_TIMEOUT_SECONDS = 5;

	// the event is already serialized, so requests and answers pass as they are

	private static final MethodDescriptor.Marshaller<byte[]> IDENTITY_MARSHALLER = new MethodDescriptor.Marshaller<>() {

		@Override
		public InputStream stream(byte[] value) {
			return new ByteArrayInputStream(value);
		}

		@Override
		public byte[] parse(InputStream stream) {
			try {
				return stream.readAllBytes();
			} catch (IOException exception) {
				throw new RuntimeException(exception);
			}
		}
	};

	public static OkHttpChannelBuilder configureChannelBuilder(OkHttpChannelBuilder channelBuilder, boolean usePlaintext, TlsMaterial tls) {

		ValidationUtils.requireNonNull(channelBuilder, "channelBuilder is required");
		ValidationUtils.requireNonNull(tls, "tls is required");

		if (usePlaintext) {
			channelBuilder.usePlaintext();
		} else if (tls.isEnabled()) {
			channelBuilder.sslSocketFactory(tls.getKeyStoreAndTrustStoreSSLContext().getSocketFactory());
		}

		return channelBuilder;
	}

	public static MethodDescriptor<byte[], byte[]> createMethodDescriptor(String fullMethodName) {
		return MethodDescriptor.<byte[], byte[]>newBuilder()
			.setType(MethodDescriptor.MethodType.UNARY)
			.setFullMethodName(fullMethodName)
			.setRequestMarshaller(IDENTITY_MARSHALLER)
			.setResponseMarshaller(IDENTITY_MARSHALLER)
			.build();
	}

	// a server that refuses the empty request has answered, which proves the connection

	public static void verifyConnection(Channel channel, MethodDescriptor<byte[], byte[]> methodDescriptor, Duration timeout) {
		try {
			call(channel, methodDescriptor, timeout, new byte[0]);
		} catch (StatusRuntimeException exception) {

			var code = exception.getStatus().getCode();

			if (code == Status.Code.UNAVAILABLE || code == Status.Code.DEADLINE_EXCEEDED) {
				throw exception;
			}
		}
	}

	// gRPC refuses names with other characters than letters, digits, '-', '_' and '.'

	public static Metadata createStaticMetadata(Set<Map.Entry<String, String>> customHeaders) {

		ValidationUtils.requireNonNull(customHeaders, "customHeaders is required");

		var metadata = new Metadata();

		for (var entry : customHeaders) {
			try {
				put(metadata, entry.getKey(), entry.getValue());
			} catch (IllegalArgumentException exception) {
				throw new IllegalStateException("the header '" + entry.getKey() + "' cannot be sent: " + exception.getMessage(), exception);
			}
		}

		return metadata;
	}

	public static Metadata createMetadata(EventMessage message, Metadata staticMetadata) {

		ValidationUtils.requireNonNull(message, "message is required");
		ValidationUtils.requireNonNull(staticMetadata, "staticMetadata is required");

		var metadata = new Metadata();

		metadata.merge(staticMetadata);
		put(metadata, Constants.MESSAGE_HEADER_EVENT_KIND, message.kind());
		put(metadata, Constants.MESSAGE_HEADER_EVENT_TYPE, message.eventType());
		put(metadata, Constants.MESSAGE_HEADER_CONTENT_TYPE, message.contentType());

		return metadata;
	}

	public static Channel attachMetadata(Channel channel, Metadata metadata) {
		return ClientInterceptors.intercept(channel, MetadataUtils.newAttachHeadersInterceptor(metadata));
	}

	public static byte[] call(Channel channel, MethodDescriptor<byte[], byte[]> methodDescriptor, Duration timeout, byte[] payload) {

		ValidationUtils.requireNonNull(channel, "channel is required");
		ValidationUtils.requireNonNull(timeout, "timeout is required");

		return ClientCalls.blockingUnaryCall(channel, methodDescriptor, CallOptions.DEFAULT.withDeadlineAfter(timeout.toSeconds(), TimeUnit.SECONDS), payload);
	}

	@SneakyThrows
	public static void close(ManagedChannel channel) {
		if (ValidationUtils.isNotNull(channel)) {
			channel.shutdown().awaitTermination(CLOSE_TIMEOUT_SECONDS, TimeUnit.SECONDS);
		}
	}

	private static void put(Metadata metadata, String name, String value) {
		metadata.put(Metadata.Key.of(name, Metadata.ASCII_STRING_MARSHALLER), value);
	}
}
