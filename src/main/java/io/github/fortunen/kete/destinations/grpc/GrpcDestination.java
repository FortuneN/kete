package io.github.fortunen.kete.destinations.grpc;

import java.time.Duration;
import java.util.Map;
import java.util.Set;

import io.github.fortunen.kete.Component;
import io.github.fortunen.kete.Destination;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.GrpcUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import io.grpc.ManagedChannel;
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
	private MethodDescriptor<byte[], byte[]> methodDescriptor;
	private Set<Map.Entry<String, String>> customHeadersEntrySet;

	@Override
	@SneakyThrows
	public void doInitialize() {

		ValidationUtils.requireNonNull(config, "config is required");

		timeout = config.getTimeout();
		customHeadersEntrySet = config.getCustomHeadersEntrySet();
		methodDescriptor = GrpcUtils.createMethodDescriptor(config.getFullMethodName());
		channel = config.getChannelBuilder().build();

		// verify connection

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
		var metadata = GrpcUtils.createMetadata(message, customHeadersEntrySet);

		GrpcUtils.call(GrpcUtils.attachMetadata(channel, metadata), methodDescriptor, timeout, payload);
	}

	@Override
	public void close() {
		GrpcUtils.close(channel);
	}
}
