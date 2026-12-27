package io.github.fortunen.kete.destinations.awssqs;

import java.time.Duration;
import java.util.Map;

import org.apache.commons.configuration2.MapConfiguration;

import io.github.fortunen.kete.DestinationConfig;
import io.github.fortunen.kete.utils.AwsSqsUtils;
import io.github.fortunen.kete.utils.AwsUtils;
import io.github.fortunen.kete.utils.ConfigurationUtils;
import io.github.fortunen.kete.utils.TemplateUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.SqsClientBuilder;
import software.amazon.awssdk.services.sqs.model.MessageAttributeValue;

@Data
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
public class AwsSqsDestinationConfig extends DestinationConfig {

	public static final String QUEUE = "queue";
	public static final String SUBJECT = "subject";
	public static final String ACCOUNT_ID = AwsUtils.ACCOUNT_ID;
	public static final String ATTRIBUTES = "attributes";
	public static final int DEFAULT_TIMEOUT_SECONDS = 10;
	public static final String ENDPOINT_URL = AwsUtils.ENDPOINT_URL;
	public static final String TIMEOUT_SECONDS = "timeout-seconds";
	public static final String MESSAGE_GROUP_ID = AwsUtils.MESSAGE_GROUP_ID;
	public static final String DEFAULT_EMULATOR_ACCOUNT_ID = AwsUtils.DEFAULT_EMULATOR_ACCOUNT_ID;
	public static final String MESSAGE_DEDUPLICATION_ID = "message-deduplication-id";

	private String queue;
	private String region;
	private String queueUrl;
	private String accountId;
	private Duration timeout;
	private int timeoutSeconds;
	private String endpointUrl;
	private String queueUrlBase;
	private String messageGroupId;
	private boolean hasFifoGroupId;
	private boolean isQueueTemplated;
	private String messageDeduplicationId;
	private boolean hasFifoDeduplicationId;
	private SqsClientBuilder sqsClientBuilder;
	private MapConfiguration attributesConfig;
	private Map<String, MessageAttributeValue> staticAttributes;

	@Override
	protected void doInitialize() {

		ValidationUtils.requireNonNull(configuration, "configuration is required");

		// endpoint-url (optional)

		endpointUrl = AwsUtils.getEndpointUrl(configuration);

		// authentication-type (optional)

		if (hasAuthenticationType) {
			AwsUtils.validateAuthenticationTypeCrossContamination(authenticationType, configuration);
		}

		// region

		region = AwsUtils.requireRegion(configuration);

		// queue (required)

		queue = ValidationUtils.requireNonBlank(configuration.getString(QUEUE, "").trim(), "'" + QUEUE + "' is required for aws-sqs destinations");

		// settings of other destinations

		ConfigurationUtils.requireNotSet(configuration, "cannot be set for aws-sqs destinations", "topic", SUBJECT, "stream", "partition-key");

		// account-id

		accountId = AwsUtils.getAccountId(configuration, endpointUrl);

		// FIFO rules

		messageGroupId = configuration.getString(MESSAGE_GROUP_ID, "").trim();
		messageDeduplicationId = configuration.getString(MESSAGE_DEDUPLICATION_ID, "").trim();

		AwsUtils.validateFifo("queue", queue, messageGroupId);

		// timeout

		timeoutSeconds = ValidationUtils.requirePositive(configuration.getInt(TIMEOUT_SECONDS, DEFAULT_TIMEOUT_SECONDS), TIMEOUT_SECONDS + " must be positive");
		timeout = Duration.ofSeconds(timeoutSeconds);

		// attributes

		attributesConfig = ConfigurationUtils.getSubSet(configuration, ATTRIBUTES);

		// queue URL

		queueUrl = AwsUtils.buildSqsQueueUrl(endpointUrl, region, accountId, queue);

		// precomputed fields

		isQueueTemplated = TemplateUtils.containsTemplate(queue);
		queueUrlBase = queueUrl.substring(0, queueUrl.lastIndexOf('/') + 1);
		hasFifoGroupId = ValidationUtils.isNotBlank(messageGroupId);
		hasFifoDeduplicationId = ValidationUtils.isNotBlank(messageDeduplicationId);
		staticAttributes = AwsUtils.createStaticAttributes(attributesConfig, customHeadersEntrySet, AwsSqsUtils::createAttribute);
		sqsClientBuilder = AwsUtils.configureClientBuilder(SqsClient.builder(), region, AwsUtils.createCredentialsProvider(authenticationType, configuration), endpointUrl, timeout, tls);
	}
}
