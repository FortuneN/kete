package io.github.fortunen.kete.destinations.awseventbridge;

import java.time.Duration;

import io.github.fortunen.kete.DestinationConfig;
import io.github.fortunen.kete.utils.AwsUtils;
import io.github.fortunen.kete.utils.ConfigurationUtils;
import io.github.fortunen.kete.utils.TemplateUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import software.amazon.awssdk.services.eventbridge.EventBridgeClient;
import software.amazon.awssdk.services.eventbridge.EventBridgeClientBuilder;

@Data
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
public class AwsEventBridgeDestinationConfig extends DestinationConfig {

	public static final String SOURCE = "source";
	public static final String EVENT_BUS = "event-bus";
	public static final int DEFAULT_TIMEOUT_SECONDS = 10;
	public static final String DETAIL_TYPE = "detail-type";
	public static final String ENDPOINT_URL = AwsUtils.ENDPOINT_URL;
	public static final String TIMEOUT_SECONDS = "timeout-seconds";

	private String source;
	private String region;
	private String eventBus;
	private Duration timeout;
	private String detailType;
	private String endpointUrl;
	private int timeoutSeconds;
	private boolean isSourceTemplated;
	private boolean isEventBusTemplated;
	private boolean isDetailTypeTemplated;
	private EventBridgeClientBuilder eventBridgeClientBuilder;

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

		// event-bus (required)

		eventBus = ValidationUtils.requireNonBlank(configuration.getString(EVENT_BUS, "").trim(), "'" + EVENT_BUS + "' is required for aws-eventbridge destinations");

		// source (required)

		source = ValidationUtils.requireNonBlank(configuration.getString(SOURCE, "").trim(), "'" + SOURCE + "' is required for aws-eventbridge destinations");

		// detail-type (required)

		detailType = ValidationUtils.requireNonBlank(configuration.getString(DETAIL_TYPE, "").trim(), "'" + DETAIL_TYPE + "' is required for aws-eventbridge destinations");

		// settings of other destinations

		ConfigurationUtils.requireNotSet(configuration, "cannot be set for aws-eventbridge destinations", "queue", "topic", "stream", "subject", "partition-key", "connection-string");

		// timeout

		timeoutSeconds = ValidationUtils.requirePositive(configuration.getInt(TIMEOUT_SECONDS, DEFAULT_TIMEOUT_SECONDS), TIMEOUT_SECONDS + " must be positive");
		timeout = Duration.ofSeconds(timeoutSeconds);

		// precomputed fields

		isSourceTemplated = TemplateUtils.containsTemplate(source);
		isEventBusTemplated = TemplateUtils.containsTemplate(eventBus);
		isDetailTypeTemplated = TemplateUtils.containsTemplate(detailType);
		eventBridgeClientBuilder = AwsUtils.configureClientBuilder(EventBridgeClient.builder(), region, AwsUtils.createCredentialsProvider(authenticationType, configuration), endpointUrl, timeout, tls);
	}
}
