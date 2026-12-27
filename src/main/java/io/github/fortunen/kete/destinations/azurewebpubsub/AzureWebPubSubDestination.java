package io.github.fortunen.kete.destinations.azurewebpubsub;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;

import com.azure.messaging.webpubsub.WebPubSubServiceClient;
import com.azure.messaging.webpubsub.WebPubSubServiceClientBuilder;

import io.github.fortunen.kete.Component;
import io.github.fortunen.kete.Destination;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.AzureWebPubSubUtils;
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
@Component(name = "azure-webpubsub")
public class AzureWebPubSubDestination extends Destination<AzureWebPubSubDestinationConfig> {

	private String hub;
	private String group;
	private boolean hasGroup;
	private boolean isHubTemplated;
	private boolean isGroupTemplated;
	private Duration timeout;
	private WebPubSubServiceClient webPubSubClient;
	private WebPubSubServiceClientBuilder webPubSubClientBuilder;
	private final ConcurrentHashMap<String, WebPubSubServiceClient> hubClientCache = new ConcurrentHashMap<>();

	@Override
	@SneakyThrows
	public void doInitialize() {

		ValidationUtils.requireNonNull(config, "config is required");

		hub = config.getHub();
		group = config.getGroup();
		timeout = config.getTimeout();
		hasGroup = config.isHasGroup();
		isHubTemplated = config.isHubTemplated();
		isGroupTemplated = config.isGroupTemplated();
		webPubSubClientBuilder = config.getWebPubSubClientBuilder();

		if (!isHubTemplated) {
			webPubSubClient = webPubSubClientBuilder.buildClient();
		}

		// verify connection

		HttpEndpointUtils.verifyConnection(config.getServiceEndpoint(), timeout, config.getTls());
	}

	@Override
	public boolean isHealthy() {
		return true; // stateless HTTP client; nothing to probe
	}

	@Override
	@SneakyThrows
	public void doSend(EventMessage message) {

		ValidationUtils.requireNonNull(message, "message is required");

		var payload = encodePayload(message.eventBody());
		var actualHub = isHubTemplated ? TemplateUtils.substitute(hub, message) : hub;
		var actualGroup = isGroupTemplated ? TemplateUtils.substitute(group, message) : group;
		var client = isHubTemplated ? hubClientCache.computeIfAbsent(actualHub, name -> AzureWebPubSubUtils.createClient(webPubSubClientBuilder, name)) : webPubSubClient;
		var toGroup = hasGroup || (isGroupTemplated && ValidationUtils.isNotBlank(actualGroup));

		if (isTextPayload(message.contentType())) {
			AzureWebPubSubUtils.sendText(client, toGroup ? actualGroup : null, message.contentType(), payload);
		} else {
			AzureWebPubSubUtils.sendBinary(client, toGroup ? actualGroup : null, payload);
		}
	}

	@Override
	public void close() {
		hubClientCache.clear();
		// WebPubSubServiceClient is stateless — no cleanup needed
	}
}
