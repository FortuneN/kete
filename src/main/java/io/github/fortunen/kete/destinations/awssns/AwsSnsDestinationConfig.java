package io.github.fortunen.kete.destinations.awssns;

import java.time.Duration;
import java.util.Map;

import org.apache.commons.configuration2.MapConfiguration;

import io.github.fortunen.kete.DestinationConfig;
import io.github.fortunen.kete.utils.AwsSnsUtils;
import io.github.fortunen.kete.utils.AwsUtils;
import io.github.fortunen.kete.utils.ConfigurationUtils;
import io.github.fortunen.kete.utils.TemplateUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.sns.SnsClientBuilder;
import software.amazon.awssdk.services.sns.model.MessageAttributeValue;

@Data
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
public class AwsSnsDestinationConfig extends DestinationConfig {

	public static final String TOPIC = "topic";
	public static final String SUBJECT = "subject";
	public static final String ACCOUNT_ID = AwsUtils.ACCOUNT_ID;
	public static final String ATTRIBUTES = "attributes";
	public static final int DEFAULT_TIMEOUT_SECONDS = 10;
	public static final String ENDPOINT_URL = AwsUtils.ENDPOINT_URL;
	public static final String TIMEOUT_SECONDS = "timeout-seconds";
	public static final String MESSAGE_GROUP_ID = AwsUtils.MESSAGE_GROUP_ID;
	public static final String DEFAULT_EMULATOR_ACCOUNT_ID = AwsUtils.DEFAULT_EMULATOR_ACCOUNT_ID;
	public static final String MESSAGE_DEDUPLICATION_ID = "message-deduplication-id";

	private String topic;
	private String region;
	private String subject;
	private String topicArn;
	private String accountId;
	private Duration timeout;
	private int timeoutSeconds;
	private String endpointUrl;
	private boolean hasSubject;
	private String messageGroupId;
	private String topicArnPrefix;
	private boolean hasFifoGroupId;
	private boolean isTopicTemplated;
	private String messageDeduplicationId;
	private boolean hasFifoDeduplicationId;
	private SnsClientBuilder snsClientBuilder;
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

		// topic (required)

		topic = ValidationUtils.requireNonBlank(configuration.getString(TOPIC, "").trim(), "'" + TOPIC + "' is required for aws-sns destinations");

		// subject (optional)

		subject = configuration.getString(SUBJECT, "").trim();

		// settings of other destinations

		ConfigurationUtils.requireNotSet(configuration, "cannot be set for aws-sns destinations", "queue", "stream", "partition-key");

		// account-id

		accountId = AwsUtils.getAccountId(configuration, endpointUrl);

		// FIFO rules

		messageGroupId = configuration.getString(MESSAGE_GROUP_ID, "").trim();
		messageDeduplicationId = configuration.getString(MESSAGE_DEDUPLICATION_ID, "").trim();

		AwsUtils.validateFifo("topic", topic, messageGroupId);

		// timeout

		timeoutSeconds = ValidationUtils.requirePositive(configuration.getInt(TIMEOUT_SECONDS, DEFAULT_TIMEOUT_SECONDS), TIMEOUT_SECONDS + " must be positive");
		timeout = Duration.ofSeconds(timeoutSeconds);

		// attributes

		attributesConfig = ConfigurationUtils.getSubSet(configuration, ATTRIBUTES);

		// topic ARN

		topicArn = AwsUtils.buildSnsTopicArn(region, accountId, topic);

		// precomputed fields

		isTopicTemplated = TemplateUtils.containsTemplate(topic);
		topicArnPrefix = topicArn.substring(0, topicArn.lastIndexOf(':') + 1);
		hasSubject = ValidationUtils.isNotBlank(subject);
		hasFifoGroupId = ValidationUtils.isNotBlank(messageGroupId);
		hasFifoDeduplicationId = ValidationUtils.isNotBlank(messageDeduplicationId);
		staticAttributes = AwsUtils.createStaticAttributes(attributesConfig, customHeadersEntrySet, AwsSnsUtils::createAttribute);
		snsClientBuilder = AwsUtils.configureClientBuilder(SnsClient.builder(), region, AwsUtils.createCredentialsProvider(authenticationType, configuration), endpointUrl, timeout, tls);
	}
}
