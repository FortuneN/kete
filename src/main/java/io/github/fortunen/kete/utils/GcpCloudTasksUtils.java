package io.github.fortunen.kete.utils;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.cloud.tasks.v2.CloudTasksGrpc;
import com.google.cloud.tasks.v2.CloudTasksGrpc.CloudTasksBlockingStub;
import com.google.cloud.tasks.v2.CreateTaskRequest;
import com.google.cloud.tasks.v2.GetQueueRequest;
import com.google.cloud.tasks.v2.HttpMethod;
import com.google.cloud.tasks.v2.HttpRequest;
import com.google.cloud.tasks.v2.ListQueuesRequest;
import com.google.cloud.tasks.v2.Task;
import com.google.protobuf.ByteString;

import io.grpc.Channel;
import io.grpc.Metadata;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.auth.MoreCallCredentials;
import io.grpc.stub.MetadataUtils;

public final class GcpCloudTasksUtils {

	private GcpCloudTasksUtils() {}

	public static final String REQUEST_PARAMS_HEADER = "x-goog-request-params";

	public static String getLocationPath(String project, String location) {
		return "projects/" + project + "/locations/" + location;
	}

	// the credentials are optional (null): an emulator needs none

	public static CloudTasksBlockingStub createStub(Channel channel, GoogleCredentials credentials) {

		var stub = CloudTasksGrpc.newBlockingStub(channel);

		return ValidationUtils.isNotNull(credentials) ? stub.withCallCredentials(MoreCallCredentials.from(credentials)) : stub;
	}

	// Google routes a request by the resource that this header names

	public static CloudTasksBlockingStub addRequestParams(CloudTasksBlockingStub stub, String requestParams) {

		ValidationUtils.requireNonNull(stub, "stub is required");

		var metadata = new Metadata();

		metadata.put(Metadata.Key.of(REQUEST_PARAMS_HEADER, Metadata.ASCII_STRING_MARSHALLER), requestParams);

		return stub.withInterceptors(MetadataUtils.newAttachHeadersInterceptor(metadata));
	}

	// a missing permission to read is no problem: Google has answered, and sending needs another one

	public static void verifyQueue(CloudTasksBlockingStub stub, String queuePath, Duration timeout) {
		acceptPermissionDenied(() -> addRequestParams(addDeadline(stub, timeout), "name=" + queuePath).getQueue(GetQueueRequest.newBuilder().setName(queuePath).build()));
	}

	public static void verifyLocation(CloudTasksBlockingStub stub, String locationPath, Duration timeout) {
		acceptPermissionDenied(() -> addRequestParams(addDeadline(stub, timeout), "parent=" + locationPath).listQueues(ListQueuesRequest.newBuilder().setParent(locationPath).setPageSize(1).build()));
	}

	public static CloudTasksBlockingStub addDeadline(CloudTasksBlockingStub stub, Duration timeout) {

		ValidationUtils.requireNonNull(stub, "stub is required");
		ValidationUtils.requireNonNull(timeout, "timeout is required");

		return stub.withDeadlineAfter(timeout.toSeconds(), TimeUnit.SECONDS);
	}

	public static CreateTaskRequest createTaskRequest(String queuePath, String httpMethod, String targetUrl, Map<String, String> headers, byte[] payload) {

		var httpRequest = HttpRequest.newBuilder()
			.setUrl(targetUrl)
			.putAllHeaders(headers)
			.setHttpMethod(HttpMethod.valueOf(httpMethod))
			.setBody(ByteString.copyFrom(payload))
			.build();

		return CreateTaskRequest.newBuilder()
			.setTask(Task.newBuilder().setHttpRequest(httpRequest).build())
			.setParent(queuePath)
			.build();
	}

	private static void acceptPermissionDenied(Runnable call) {
		try {
			call.run();
		} catch (StatusRuntimeException exception) {
			if (exception.getStatus().getCode() != Status.Code.PERMISSION_DENIED) {
				throw exception;
			}
		}
	}
}
