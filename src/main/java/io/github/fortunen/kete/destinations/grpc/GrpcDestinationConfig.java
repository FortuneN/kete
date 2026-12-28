package io.github.fortunen.kete.destinations.grpc;

import java.time.Duration;

import io.github.fortunen.kete.DestinationConfig;
import io.github.fortunen.kete.utils.GrpcUtils;
import io.github.fortunen.kete.utils.HeaderUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import io.grpc.Metadata;
import io.grpc.MethodDescriptor;
import io.grpc.okhttp.OkHttpChannelBuilder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;

@Data
@Slf4j
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
public class GrpcDestinationConfig extends DestinationConfig {

	public static final String HOST = "host";
	public static final String PORT = "port";
	public static final String METHOD = "method";
	public static final int DEFAULT_PORT = 50051;
	public static final String SERVICE = "service";
	public static final int DEFAULT_TIMEOUT_SECONDS = 10;
	public static final String USE_PLAINTEXT = "use-plaintext";
	public static final String TIMEOUT_SECONDS = "timeout-seconds";

	private int port;
	private String host;
	private String method;
	private String service;
	private Duration timeout;
	private int timeoutSeconds;
	private boolean usePlaintext;
	private String fullMethodName;
	private Metadata staticMetadata;
	private OkHttpChannelBuilder channelBuilder;

	@Override
	@SneakyThrows
	protected void doInitialize() {

		ValidationUtils.requireNonNull(configuration, "configuration is required");

		host = ValidationUtils.requireNonBlank(configuration.getString(HOST, "").trim(), HOST + " is required");
		port = ValidationUtils.requireValidPort(configuration.getInt(PORT, DEFAULT_PORT), PORT);
		service = ValidationUtils.requireNonBlank(configuration.getString(SERVICE, "").trim(), SERVICE + " is required");
		method = ValidationUtils.requireNonBlank(configuration.getString(METHOD, "").trim(), METHOD + " is required");
		timeoutSeconds = ValidationUtils.requirePositive(configuration.getInt(TIMEOUT_SECONDS, DEFAULT_TIMEOUT_SECONDS), TIMEOUT_SECONDS + " must be positive");
		timeout = Duration.ofSeconds(timeoutSeconds);
		usePlaintext = configuration.getBoolean(USE_PLAINTEXT, false);

		fullMethodName = MethodDescriptor.generateFullMethodName(service, method);

		HeaderUtils.warnAboutLostCharacters(customHeadersEntrySet, log);

		staticMetadata = GrpcUtils.createStaticMetadata(customHeadersEntrySet);
		channelBuilder = GrpcUtils.configureChannelBuilder(OkHttpChannelBuilder.forAddress(host, port), usePlaintext, tls);
	}
}
