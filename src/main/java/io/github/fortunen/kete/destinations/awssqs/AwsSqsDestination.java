package io.github.fortunen.kete.destinations.awssqs;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import io.github.fortunen.kete.Component;
import io.github.fortunen.kete.Destination;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.AwsSqsUtils;
import io.github.fortunen.kete.utils.AwsUtils;
import io.github.fortunen.kete.utils.TemplateUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.MessageAttributeValue;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;

@Data
@Component(name = "aws-sqs")
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
public class AwsSqsDestination extends Destination<AwsSqsDestinationConfig> {

	private String queue;
	private String queueUrl;
	private SqsClient sqsClient;
	private String queueUrlBase;
	private String messageGroupId;
	private boolean hasFifoGroupId;
	private boolean isQueueTemplated;
	private String messageDeduplicationId;
	private boolean hasFifoDeduplicationId;
	private Map<String, MessageAttributeValue> staticAttributes;

	@Override
	public void doInitialize() {

		ValidationUtils.requireNonNull(config, "config is required");

		queue = config.getQueue();
		queueUrl = config.getQueueUrl();
		queueUrlBase = config.getQueueUrlBase();
		hasFifoGroupId = config.isHasFifoGroupId();
		messageGroupId = config.getMessageGroupId();
		isQueueTemplated = config.isQueueTemplated();
		staticAttributes = config.getStaticAttributes();
		sqsClient = config.getSqsClientBuilder().build();
		hasFifoDeduplicationId = config.isHasFifoDeduplicationId();
		messageDeduplicationId = config.getMessageDeduplicationId();

		// verify connection

		sqsClient.listQueues(r -> r.maxResults(1));
	}

	@Override
	public boolean isHealthy() {
		return true; // stateless HTTP client; nothing to probe
	}

	@Override
	public void doSend(EventMessage message) {

		ValidationUtils.requireNonNull(message, "message is required");

		// resolve queue URL (skip template substitution if queue is static)

		var actualQueueUrl = queueUrl;

		if (isQueueTemplated) {
			var actualQueue = TemplateUtils.substitute(queue, message);
			if (!actualQueue.equals(queue)) {
				actualQueueUrl = queueUrlBase + actualQueue;
			}
		}

		// request

		var request = SendMessageRequest.builder()
			.queueUrl(actualQueueUrl)
			.messageBody(new String(encodePayload(message.eventBody()), StandardCharsets.UTF_8))
			.messageAttributes(AwsUtils.createAttributes(message, staticAttributes, AwsSqsUtils::createAttribute))
			.messageGroupId(hasFifoGroupId ? TemplateUtils.substitute(messageGroupId, message) : null)
			.messageDeduplicationId(hasFifoDeduplicationId ? TemplateUtils.substitute(messageDeduplicationId, message) : null)
			.build();

		sqsClient.sendMessage(request);
	}

	@Override
	public void close() {
		ValidationUtils.tryClose(sqsClient, "sqsClient");
	}
}
