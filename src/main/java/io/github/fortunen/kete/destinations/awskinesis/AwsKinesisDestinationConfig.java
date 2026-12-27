package io.github.fortunen.kete.destinations.awskinesis;

import java.time.Duration;

import io.github.fortunen.kete.DestinationConfig;
import io.github.fortunen.kete.utils.AwsUtils;
import io.github.fortunen.kete.utils.ConfigurationUtils;
import io.github.fortunen.kete.utils.TemplateUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import software.amazon.awssdk.services.kinesis.KinesisClient;
import software.amazon.awssdk.services.kinesis.KinesisClientBuilder;

@Data
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
public class AwsKinesisDestinationConfig extends DestinationConfig {

	public static final String STREAM = "stream";
	public static final int DEFAULT_TIMEOUT_SECONDS = 10;
	public static final String ENDPOINT_URL = AwsUtils.ENDPOINT_URL;
	public static final String PARTITION_KEY = "partition-key";
	public static final String TIMEOUT_SECONDS = "timeout-seconds";

	private String stream;
	private String region;
	private Duration timeout;
	private String endpointUrl;
	private int timeoutSeconds;
	private String partitionKey;
	private boolean isStreamTemplated;
	private boolean isPartitionKeyTemplated;
	private KinesisClientBuilder kinesisClientBuilder;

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

		// stream (required)

		stream = ValidationUtils.requireNonBlank(configuration.getString(STREAM, "").trim(), "'" + STREAM + "' is required for aws-kinesis destinations");

		// partition-key (required)

		partitionKey = ValidationUtils.requireNonBlank(configuration.getString(PARTITION_KEY, "").trim(), "'" + PARTITION_KEY + "' is required for aws-kinesis destinations");

		// settings of other destinations

		ConfigurationUtils.requireNotSet(configuration, "cannot be set for aws-kinesis destinations", "queue", "topic", "subject", "message-group-id", "message-deduplication-id");

		// timeout

		timeoutSeconds = ValidationUtils.requirePositive(configuration.getInt(TIMEOUT_SECONDS, DEFAULT_TIMEOUT_SECONDS), TIMEOUT_SECONDS + " must be positive");
		timeout = Duration.ofSeconds(timeoutSeconds);

		// precomputed fields

		isStreamTemplated = TemplateUtils.containsTemplate(stream);
		isPartitionKeyTemplated = TemplateUtils.containsTemplate(partitionKey);
		kinesisClientBuilder = AwsUtils.configureClientBuilder(KinesisClient.builder(), region, AwsUtils.createCredentialsProvider(authenticationType, configuration), endpointUrl, timeout, tls);
	}
}
