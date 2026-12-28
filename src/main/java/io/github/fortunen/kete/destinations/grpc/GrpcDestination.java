package io.github.fortunen.kete.destinations.grpc;

import java.time.Duration;

import io.github.fortunen.kete.Component;
import io.github.fortunen.kete.Destination;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.GrpcUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import io.grpc.ManagedChannel;
import io.grpc.Metadata;
import io.grpc.MethodDescriptor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.SneakyThrows;

@Data
@Component(name = "grpc")
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
public class GrpcDestination extends Destination<GrpcDestinationConfig> {

	private Duration timeout;
	private ManagedChannel channel;
	private Metadata staticMetadata;
	private MethodDescriptor<byte[], byte[]> methodDescriptor;

	@Override
	@SneakyThrows
	public void doInitialize() {

		ValidationUtils.requireNonNull(config, "config is required");

		timeout = config.getTimeout();
		staticMetadata = config.getStaticMetadata();
		methodDescriptor = GrpcUtils.createMethodDescriptor(config.getFullMethodName());
		channel = config.getChannelBuilder().build();

		GrpcUtils.verifyConnection(channel, methodDescriptor, timeout);
	}

	@Override
	public boolean isHealthy() {
		return true; // gRPC channels re-establish transports on demand; failures surface on send
	}

	@Override
	@SneakyThrows
	public void doSend(EventMessage message) {

		ValidationUtils.requireNonNull(message, "message is required");

		var payload = encodePayload(message.eventBody());
		var metadata = GrpcUtils.createMetadata(message, staticMetadata);

		GrpcUtils.call(GrpcUtils.attachMetadata(channel, metadata), methodDescriptor, timeout, payload);
	}

	@Override
	public void doClose() {
		GrpcUtils.close(channel);
	}
}
