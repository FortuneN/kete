package io.github.fortunen.kete.destinations.azureservicebus;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.azure.messaging.servicebus.ServiceBusClientBuilder;
import com.azure.messaging.servicebus.ServiceBusSenderClient;

import io.github.fortunen.kete.Component;
import io.github.fortunen.kete.Destination;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.AzureServiceBusUtils;
import io.github.fortunen.kete.utils.TemplateUtils;
import io.github.fortunen.kete.utils.TimeUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.SneakyThrows;

@Data
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
@Component(name = "azure-servicebus")
public class AzureServiceBusDestination extends Destination<AzureServiceBusDestinationConfig> {

	private String queue;
	private String topic;
	private String subject;
	private String sessionId;
	private boolean hasQueue;
	private boolean hasTopic;
	private int timeoutMillis;
	private boolean hasSubject;
	private boolean hasSessionId;
	private int serviceEndpointPort;
	private boolean isQueueTemplated;
	private boolean isTopicTemplated;
	private boolean isSubjectTemplated;
	private String serviceEndpointHost;
	private boolean isSessionIdTemplated;
	private ServiceBusSenderClient senderClient;
	private ServiceBusClientBuilder serviceBusClientBuilder;
	private Set<Map.Entry<String, String>> customHeadersEntrySet;
	private final ConcurrentHashMap<String, ServiceBusSenderClient> senderClientCache = new ConcurrentHashMap<>();

	@Override
	@SneakyThrows
	public void doInitialize() {

		ValidationUtils.requireNonNull(config, "config is required");

		queue = config.getQueue();
		topic = config.getTopic();
		subject = config.getSubject();
		hasQueue = config.isHasQueue();
		hasTopic = config.isHasTopic();
		sessionId = config.getSessionId();
		hasSubject = config.isHasSubject();
		hasSessionId = config.isHasSessionId();
		isQueueTemplated = config.isQueueTemplated();
		isTopicTemplated = config.isTopicTemplated();
		isSubjectTemplated = config.isSubjectTemplated();
		isSessionIdTemplated = config.isSessionIdTemplated();
		timeoutMillis = TimeUtils.toMillis(config.getTimeout());
		serviceEndpointHost = config.getServiceEndpointHost();
		serviceEndpointPort = config.getServiceEndpointPort();
		customHeadersEntrySet = config.getCustomHeadersEntrySet();
		serviceBusClientBuilder = config.getServiceBusClientBuilder();

		if (hasQueue && !isQueueTemplated) {
			senderClient = AzureServiceBusUtils.createSender(serviceBusClientBuilder, queue, true);
		} else if (hasTopic && !isTopicTemplated) {
			senderClient = AzureServiceBusUtils.createSender(serviceBusClientBuilder, topic, false);
		}

		AzureServiceBusUtils.verifyConnection(serviceEndpointHost, serviceEndpointPort, timeoutMillis);
	}

	@Override
	public boolean isHealthy() {
		return true; // ServiceBusSenderClient exposes no cheap connection-state probe; failures surface on send
	}

	@Override
	@SneakyThrows
	public void doSend(EventMessage message) {

		ValidationUtils.requireNonNull(message, "message is required");

		var name = hasQueue ? queue : topic;
		var isNameTemplated = hasQueue ? isQueueTemplated : isTopicTemplated;
		var client = isNameTemplated ? senderClientCache.computeIfAbsent(TemplateUtils.substitute(name, message), key -> AzureServiceBusUtils.createSender(serviceBusClientBuilder, key, hasQueue)) : senderClient;
		var actualSubject = isSubjectTemplated ? TemplateUtils.substitute(subject, message) : subject;
		var actualSessionId = isSessionIdTemplated ? TemplateUtils.substitute(sessionId, message) : sessionId;

		client.sendMessage(AzureServiceBusUtils.createMessage(message, customHeadersEntrySet, hasSubject ? actualSubject : null, hasSessionId ? actualSessionId : null));
	}

	@Override
	public void doClose() {
		ValidationUtils.tryClose(senderClient, "ServiceBusSenderClient");
		senderClientCache.values().forEach(c -> ValidationUtils.tryClose(c, "ServiceBusSenderClient"));
		senderClientCache.clear();
	}
}
