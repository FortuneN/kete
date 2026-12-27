package io.github.fortunen.kete.destinations.gcpcloudtasks;

import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.google.cloud.tasks.v2.CloudTasksGrpc;

import io.github.fortunen.kete.Component;
import io.github.fortunen.kete.Destination;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.GcpCloudTasksUtils;
import io.github.fortunen.kete.utils.GcpUtils;
import io.github.fortunen.kete.utils.GrpcUtils;
import io.github.fortunen.kete.utils.TemplateUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import io.grpc.ManagedChannel;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.SneakyThrows;

@Data
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
@Component(name = "gcp-cloud-tasks")
public class GcpCloudTasksDestination extends Destination<GcpCloudTasksDestinationConfig> {

	private String queue;
	private String targetUrl;
	private Duration timeout;
	private String httpMethod;
	private ManagedChannel channel;
	private String parentPathPrefix;
	private boolean isQueueTemplated;
	private boolean hasTimeoutSeconds;
	private CloudTasksGrpc.CloudTasksBlockingStub stub;
	private Set<Map.Entry<String, String>> customHeadersEntrySet;
	private final ConcurrentHashMap<String, String> parentPathCache = new ConcurrentHashMap<>();

	@Override
	@SneakyThrows
	public void doInitialize() {

		ValidationUtils.requireNonNull(config, "config is required");

		queue = config.getQueue();
		timeout = config.getTimeout();
		hasTimeoutSeconds = config.isHasTimeoutSeconds();
		targetUrl = config.getTargetUrl();
		httpMethod = config.getHttpMethod();
		isQueueTemplated = config.isQueueTemplated();
		channel = config.getChannelBuilder().build();
		stub = GcpCloudTasksUtils.createStub(channel, config.isAuthenticated() ? config.getCredentials() : null);
		parentPathPrefix = config.getParentPathPrefix();
		customHeadersEntrySet = config.getCustomHeadersEntrySet();

		// verify connection

		if (isQueueTemplated) {
			GcpCloudTasksUtils.verifyLocation(stub, GcpCloudTasksUtils.getLocationPath(config.getProject(), config.getLocation()), timeout);
		} else {
			GcpCloudTasksUtils.verifyQueue(stub, parentPathPrefix + queue, timeout);
		}
	}

	@Override
	public boolean isHealthy() {
		return true; // gRPC channels re-establish transports on demand; failures surface on send
	}

	@Override
	@SneakyThrows
	public void doSend(EventMessage message) {

		ValidationUtils.requireNonNull(message, "message is required");

		var actualQueue = isQueueTemplated ? TemplateUtils.substitute(queue, message) : queue;
		var parentPath = parentPathCache.computeIfAbsent(actualQueue, name -> parentPathPrefix + name);
		var headers = GcpUtils.createHeaders(message, customHeadersEntrySet);
		var request = GcpCloudTasksUtils.createTaskRequest(parentPath, httpMethod, targetUrl, headers, encodePayload(message.eventBody()));
		var callStub = hasTimeoutSeconds ? GcpCloudTasksUtils.addDeadline(stub, timeout) : stub;

		GcpCloudTasksUtils.addRequestParams(callStub, "parent=" + parentPath).createTask(request);
	}

	@Override
	public void close() {
		GrpcUtils.close(channel);
	}
}
