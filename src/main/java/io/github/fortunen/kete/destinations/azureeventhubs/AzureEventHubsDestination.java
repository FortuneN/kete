package io.github.fortunen.kete.destinations.azureeventhubs;

import java.util.List;
import java.util.Map;
import java.util.Set;

import com.azure.messaging.eventhubs.EventHubProducerClient;

import io.github.fortunen.kete.Component;
import io.github.fortunen.kete.Destination;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.AzureEventHubsUtils;
import io.github.fortunen.kete.utils.TemplateUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.SneakyThrows;

@Data
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
@Component(name = "azure-eventhubs")
public class AzureEventHubsDestination extends Destination<AzureEventHubsDestinationConfig> {

	private String partitionId;
	private String partitionKey;
	private boolean hasPartitionId;
	private boolean hasPartitionKey;
	private boolean isPartitionKeyTemplated;
	private EventHubProducerClient producerClient;
	private Set<Map.Entry<String, String>> customHeadersEntrySet;

	@Override
	@SneakyThrows
	public void doInitialize() {

		ValidationUtils.requireNonNull(config, "config is required");

		partitionId = config.getPartitionId();
		partitionKey = config.getPartitionKey();
		hasPartitionId = config.isHasPartitionId();
		hasPartitionKey = config.isHasPartitionKey();
		customHeadersEntrySet = config.getCustomHeadersEntrySet();
		isPartitionKeyTemplated = config.isPartitionKeyTemplated();
		producerClient = config.getEventHubClientBuilder().buildProducerClient();

		// verify connection

		producerClient.getEventHubProperties();
	}

	@Override
	public boolean isHealthy() {
		return true; // EventHubProducerClient exposes no cheap connection-state probe; failures surface on send
	}

	@Override
	@SneakyThrows
	public void doSend(EventMessage message) {

		ValidationUtils.requireNonNull(message, "message is required");

		var actualPartitionKey = isPartitionKeyTemplated ? TemplateUtils.substitute(partitionKey, message) : partitionKey;
		var eventData = AzureEventHubsUtils.createEventData(message, customHeadersEntrySet);
		var sendOptions = AzureEventHubsUtils.createSendOptions(hasPartitionKey ? actualPartitionKey : null, hasPartitionId ? partitionId : null);

		producerClient.send(List.of(eventData), sendOptions);
	}

	@Override
	public void close() {
		ValidationUtils.tryClose(producerClient, "producerClient");
	}
}
