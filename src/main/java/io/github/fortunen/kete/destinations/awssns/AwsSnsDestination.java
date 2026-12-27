package io.github.fortunen.kete.destinations.awssns;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import io.github.fortunen.kete.Component;
import io.github.fortunen.kete.Destination;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.AwsSnsUtils;
import io.github.fortunen.kete.utils.AwsUtils;
import io.github.fortunen.kete.utils.TemplateUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.sns.model.MessageAttributeValue;
import software.amazon.awssdk.services.sns.model.PublishRequest;

@Data
@Component(name = "aws-sns")
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
public class AwsSnsDestination extends Destination<AwsSnsDestinationConfig> {

	private String topic;
	private String subject;
	private String topicArn;
	private boolean hasSubject;
	private SnsClient snsClient;
	private String topicArnPrefix;
	private String messageGroupId;
	private boolean hasFifoGroupId;
	private boolean isTopicTemplated;
	private String messageDeduplicationId;
	private boolean hasFifoDeduplicationId;
	private Map<String, MessageAttributeValue> staticAttributes;

	@Override
	public void doInitialize() {

		ValidationUtils.requireNonNull(config, "config is required");

		topic = config.getTopic();
		subject = config.getSubject();
		topicArn = config.getTopicArn();
		hasSubject = config.isHasSubject();
		hasFifoGroupId = config.isHasFifoGroupId();
		topicArnPrefix = config.getTopicArnPrefix();
		messageGroupId = config.getMessageGroupId();
		isTopicTemplated = config.isTopicTemplated();
		staticAttributes = config.getStaticAttributes();
		snsClient = config.getSnsClientBuilder().build();
		hasFifoDeduplicationId = config.isHasFifoDeduplicationId();
		messageDeduplicationId = config.getMessageDeduplicationId();

		// verify connection

		snsClient.listTopics();
	}

	@Override
	public boolean isHealthy() {
		return true; // stateless HTTP client; nothing to probe
	}

	@Override
	public void doSend(EventMessage message) {

		ValidationUtils.requireNonNull(message, "message is required");

		// resolve topic ARN (skip template substitution if topic is static)

		var actualTopicArn = topicArn;

		if (isTopicTemplated) {
			var actualTopic = TemplateUtils.substitute(topic, message);
			if (!actualTopic.equals(topic)) {
				actualTopicArn = topicArnPrefix + actualTopic;
			}
		}

		// request

		var request = PublishRequest.builder()
			.topicArn(actualTopicArn)
			.message(new String(encodePayload(message.eventBody()), StandardCharsets.UTF_8))
			.messageAttributes(AwsUtils.createAttributes(message, staticAttributes, AwsSnsUtils::createAttribute))
			.subject(hasSubject ? TemplateUtils.substitute(subject, message) : null)
			.messageGroupId(hasFifoGroupId ? TemplateUtils.substitute(messageGroupId, message) : null)
			.messageDeduplicationId(hasFifoDeduplicationId ? TemplateUtils.substitute(messageDeduplicationId, message) : null)
			.build();

		snsClient.publish(request);
	}

	@Override
	public void close() {
		ValidationUtils.tryClose(snsClient, "snsClient");
	}
}
