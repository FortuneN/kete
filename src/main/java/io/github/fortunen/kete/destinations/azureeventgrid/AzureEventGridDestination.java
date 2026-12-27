package io.github.fortunen.kete.destinations.azureeventgrid;

import com.azure.core.util.BinaryData;
import com.azure.messaging.eventgrid.EventGridEvent;
import com.azure.messaging.eventgrid.EventGridPublisherClient;

import io.github.fortunen.kete.Component;
import io.github.fortunen.kete.Destination;
import io.github.fortunen.kete.EventMessage;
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
@Component(name = "azure-eventgrid")
public class AzureEventGridDestination extends Destination<AzureEventGridDestinationConfig> {

	private String subject;
	private String eventType;
	private String dataVersion;
	private boolean hasSubject;
	private boolean isSubjectTemplated;
	private boolean isEventTypeTemplated;
	private EventGridPublisherClient<EventGridEvent> publisherClient;

	@Override
	@SneakyThrows
	public void doInitialize() {

		ValidationUtils.requireNonNull(config, "config is required");

		subject = config.getSubject();
		eventType = config.getEventType();
		hasSubject = config.isHasSubject();
		dataVersion = config.getDataVersion();
		isSubjectTemplated = config.isSubjectTemplated();
		isEventTypeTemplated = config.isEventTypeTemplated();
		publisherClient = config.getEventGridClientBuilder().buildEventGridEventPublisherClient();

		// verify connection

		HttpEndpointUtils.verifyConnection(config.getEndpoint(), config.getTimeout(), config.getTls());
	}

	@Override
	public boolean isHealthy() {
		return true; // stateless HTTP client; nothing to probe
	}

	@Override
	@SneakyThrows
	public void doSend(EventMessage message) {

		ValidationUtils.requireNonNull(message, "message is required");

		var actualSubject = hasSubject ? (isSubjectTemplated ? TemplateUtils.substitute(subject, message) : subject) : message.eventType();
		var actualEventType = isEventTypeTemplated ? TemplateUtils.substitute(eventType, message) : eventType;
		var payload = encodePayload(message.eventBody());

		publisherClient.sendEvent(new EventGridEvent(actualSubject, actualEventType, BinaryData.fromBytes(payload), dataVersion));
	}

	@Override
	public void close() {
		// EventGridPublisherClient is stateless HTTP — no cleanup needed
	}
}
