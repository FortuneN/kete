package io.github.fortunen.kete.testutils;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.apache.kafka.common.message.ApiVersionsResponseData;
import org.apache.kafka.common.message.ApiVersionsResponseData.ApiVersion;
import org.apache.kafka.common.message.DescribeClusterResponseData;
import org.apache.kafka.common.message.DescribeClusterResponseData.DescribeClusterBroker;
import org.apache.kafka.common.message.MetadataResponseData;
import org.apache.kafka.common.message.MetadataResponseData.MetadataResponseBroker;
import org.apache.kafka.common.protocol.ApiKeys;
import org.apache.kafka.common.protocol.ApiMessage;
import org.apache.kafka.common.requests.RequestHeader;
import org.apache.kafka.common.requests.RequestUtils;

// Knows as much of the Kafka protocol as an admin client without a login needs to describe the cluster, which has this one broker

public final class FakeKafka implements AutoCloseable {

	private static final int BROKER_ID = 1;
	private static final String CLUSTER_ID = "fake-cluster";

	private final ServerSocket serverSocket;
	private final Set<Socket> openConnections = ConcurrentHashMap.newKeySet();
	private final Set<ApiKeys> answeredRequests = ConcurrentHashMap.newKeySet();

	public FakeKafka() throws IOException {
		serverSocket = new ServerSocket(0, 0, InetAddress.getLoopbackAddress());
		Thread.ofPlatform().daemon().start(this::accept);
	}

	public String getBootstrapServers() {
		return getHost() + ":" + serverSocket.getLocalPort();
	}

	public Set<ApiKeys> getAnsweredRequests() {
		return Set.copyOf(answeredRequests);
	}

	public int getOpenConnections() {
		return openConnections.size();
	}

	private String getHost() {
		return serverSocket.getInetAddress().getHostAddress();
	}

	private void accept() {
		while (!serverSocket.isClosed()) {
			try {

				var connection = serverSocket.accept();

				openConnections.add(connection);
				Thread.ofPlatform().daemon().start(() -> serve(connection));

			} catch (IOException exception) {
				return;
			}
		}
	}

	private void serve(Socket connection) {
		try (connection) {

			var input = new DataInputStream(connection.getInputStream());
			var output = new DataOutputStream(connection.getOutputStream());

			while (true) {

				var request = RequestHeader.parse(ByteBuffer.wrap(input.readNBytes(input.readInt())));
				var responseHeader = request.toResponseHeader();
				var response = RequestUtils.serialize(responseHeader.data(), responseHeader.headerVersion(), createResponse(request.apiKey()), request.apiVersion());

				output.writeInt(response.remaining());
				output.write(response.array(), response.arrayOffset() + response.position(), response.remaining());
				answeredRequests.add(request.apiKey());
			}

		} catch (IOException exception) {
			// the client dropped the connection
		} finally {
			openConnections.remove(connection);
		}
	}

	private ApiMessage createResponse(ApiKeys apiKey) {
		return switch (apiKey) {
			case API_VERSIONS -> createApiVersions();
			case METADATA -> createMetadata();
			case DESCRIBE_CLUSTER -> createClusterDescription();
			default -> throw new IllegalStateException("no answer for " + apiKey);
		};
	}

	private static ApiMessage createApiVersions() {

		var response = new ApiVersionsResponseData();

		for (var apiKey : List.of(ApiKeys.API_VERSIONS, ApiKeys.METADATA, ApiKeys.DESCRIBE_CLUSTER)) {
			response.apiKeys().add(new ApiVersion().setApiKey(apiKey.id).setMinVersion(apiKey.oldestVersion()).setMaxVersion(apiKey.latestVersion()));
		}

		return response;
	}

	private ApiMessage createMetadata() {

		var response = new MetadataResponseData().setClusterId(CLUSTER_ID).setControllerId(BROKER_ID);

		response.brokers().add(new MetadataResponseBroker().setNodeId(BROKER_ID).setHost(getHost()).setPort(serverSocket.getLocalPort()));

		return response;
	}

	private ApiMessage createClusterDescription() {

		var response = new DescribeClusterResponseData().setClusterId(CLUSTER_ID).setControllerId(BROKER_ID);

		response.brokers().add(new DescribeClusterBroker().setBrokerId(BROKER_ID).setHost(getHost()).setPort(serverSocket.getLocalPort()));

		return response;
	}

	@Override
	public void close() throws IOException {
		serverSocket.close();
		for (var connection : openConnections) {
			connection.close();
		}
	}
}
