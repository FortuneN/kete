package io.github.fortunen.kete.destinations.azurestoragequeue;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;

import com.azure.storage.queue.QueueClient;
import com.azure.storage.queue.QueueClientBuilder;

import io.github.fortunen.kete.Component;
import io.github.fortunen.kete.Destination;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.AzureStorageQueueUtils;
import io.github.fortunen.kete.utils.HttpEndpointUtils;
import io.github.fortunen.kete.utils.TemplateUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.SneakyThrows;

@Data
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
@Component(name = "azure-storage-queue")
public class AzureStorageQueueDestination extends Destination<AzureStorageQueueDestinationConfig> {

	private String queue;
	private Duration timeout;
	private Duration messageTtl;
	private QueueClient queueClient;
	private boolean isQueueTemplated;
	private QueueClientBuilder queueClientBuilder;
	private final ConcurrentHashMap<String, QueueClient> queueClientCache = new ConcurrentHashMap<>();

	@Override
	@SneakyThrows
	public void doInitialize() {

		ValidationUtils.requireNonNull(config, "config is required");

		queue = config.getQueue();
		timeout = config.getTimeout();
		messageTtl = config.getMessageTtlDuration();
		isQueueTemplated = config.isQueueTemplated();
		queueClientBuilder = config.getQueueClientBuilder();

		if (!isQueueTemplated) {
			queueClient = AzureStorageQueueUtils.createClient(queueClientBuilder, queue);
		}

		// verify connection

		HttpEndpointUtils.verifyConnection(config.getQueueServiceEndpoint(), timeout, config.getTls());
	}

	@Override
	public boolean isHealthy() {
		return true; // stateless HTTP client; nothing to probe
	}

	@Override
	@SneakyThrows
	public void doSend(EventMessage message) {

		ValidationUtils.requireNonNull(message, "message is required");

		var actualQueue = isQueueTemplated ? TemplateUtils.substitute(queue, message) : queue;
		var client = isQueueTemplated ? queueClientCache.computeIfAbsent(actualQueue, name -> AzureStorageQueueUtils.createClient(queueClientBuilder, name)) : queueClient;
		var payload = encodePayload(message.eventBody());

		AzureStorageQueueUtils.send(client, new String(payload, StandardCharsets.UTF_8), messageTtl, timeout);
	}

	@Override
	public void close() {
		queueClientCache.clear();
		// QueueClient does not implement Closeable — no cleanup needed
	}
}
