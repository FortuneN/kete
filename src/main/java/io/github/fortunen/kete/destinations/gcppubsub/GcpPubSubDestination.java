package io.github.fortunen.kete.destinations.gcppubsub;

import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.google.api.services.pubsub.Pubsub;

import io.github.fortunen.kete.Component;
import io.github.fortunen.kete.Destination;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.GcpPubSubUtils;
import io.github.fortunen.kete.utils.GcpUtils;
import io.github.fortunen.kete.utils.TemplateUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.SneakyThrows;

@Data
@Component(name = "gcp-pubsub")
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
public class GcpPubSubDestination extends Destination<GcpPubSubDestinationConfig> {

	private String topic;
	private Pubsub pubsub;
	private Duration timeout;
	private String orderingKey;
	private boolean hasOrderingKey;
	private boolean isTopicTemplated;
	private String publishTopicPrefix;
	private boolean isOrderingKeyTemplated;
	private Set<Map.Entry<String, String>> customHeadersEntrySet;
	private final ConcurrentHashMap<String, String> topicNameCache = new ConcurrentHashMap<>();

	@Override
	@SneakyThrows
	public void doInitialize() {

		ValidationUtils.requireNonNull(config, "config is required");

		topic = config.getTopic();
		timeout = config.getTimeout();
		orderingKey = config.getOrderingKey();
		hasOrderingKey = config.isHasOrderingKey();
		isTopicTemplated = config.isTopicTemplated();
		publishTopicPrefix = config.getPublishTopicPrefix();
		isOrderingKeyTemplated = config.isOrderingKeyTemplated();
		customHeadersEntrySet = config.getCustomHeadersEntrySet();
		pubsub = GcpPubSubUtils.createClient(config.getHttpTransport(), config.getUrl(), GcpPubSubUtils.createRequestInitializer(config.getCredentials(), config.isHasTimeoutSeconds() ? timeout : null));

		// verify connection

		if (isTopicTemplated) {
			GcpPubSubUtils.verifyProject(pubsub, config.getProject());
		} else {
			GcpPubSubUtils.verifyTopic(pubsub, publishTopicPrefix + topic);
		}
	}

	@Override
	public boolean isHealthy() {
		return true; // stateless HTTP client; nothing to probe
	}

	@Override
	@SneakyThrows
	public void doSend(EventMessage message) {

		ValidationUtils.requireNonNull(message, "message is required");

		var actualTopic = isTopicTemplated ? TemplateUtils.substitute(topic, message) : topic;
		var actualOrderingKey = isOrderingKeyTemplated ? TemplateUtils.substitute(orderingKey, message) : orderingKey;
		var topicPath = topicNameCache.computeIfAbsent(actualTopic, name -> publishTopicPrefix + name);
		var attributes = GcpUtils.createHeaders(message, customHeadersEntrySet);

		GcpPubSubUtils.publish(pubsub, topicPath, GcpPubSubUtils.createMessage(message.eventBody(), attributes, hasOrderingKey ? actualOrderingKey : null));
	}

	@Override
	public void close() {
		// Pubsub client is stateless — no cleanup needed
	}
}
