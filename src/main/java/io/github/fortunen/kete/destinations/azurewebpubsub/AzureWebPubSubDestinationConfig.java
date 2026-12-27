package io.github.fortunen.kete.destinations.azurewebpubsub;

import java.time.Duration;

import com.azure.core.http.HttpClient;
import com.azure.messaging.webpubsub.WebPubSubServiceClientBuilder;

import io.github.fortunen.kete.DestinationConfig;
import io.github.fortunen.kete.utils.AzureWebPubSubUtils;
import io.github.fortunen.kete.utils.AzureUtils;
import io.github.fortunen.kete.utils.TemplateUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.SneakyThrows;

@Data
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true, exclude = {"connectionString"})
public class AzureWebPubSubDestinationConfig extends DestinationConfig {

	public static final String HUB = "hub";
	public static final String GROUP = "group";
	public static final String ENDPOINT = AzureUtils.ENDPOINT;
	public static final int DEFAULT_TIMEOUT_SECONDS = 10;
	public static final String TIMEOUT_SECONDS = "timeout-seconds";
	public static final String CONNECTION_STRING = AzureUtils.CONNECTION_STRING;

	private String hub;
	private String group;
	private Duration timeout;
	private boolean hasGroup;
	private int timeoutSeconds;
	private HttpClient httpClient;
	private boolean isHubTemplated;
	private String connectionString;
	private boolean isGroupTemplated;
	private String serviceEndpoint;
	private WebPubSubServiceClientBuilder webPubSubClientBuilder;

	@Override
	@SneakyThrows
	protected void doInitialize() {

		ValidationUtils.requireNonNull(configuration, "configuration is required");

		connectionString = configuration.getString(CONNECTION_STRING, "").trim();

		AzureUtils.validateAuthentication(authenticationType, CONNECTION_STRING, connectionString);

		var endpoint = configuration.getString(ENDPOINT, "").trim();

		hub = ValidationUtils.requireNonBlank(configuration.getString(HUB, "").trim(), HUB + " is required");
		group = configuration.getString(GROUP, "").trim();
		hasGroup = ValidationUtils.isNotBlank(group);
		timeoutSeconds = ValidationUtils.requirePositive(configuration.getInt(TIMEOUT_SECONDS, DEFAULT_TIMEOUT_SECONDS), TIMEOUT_SECONDS + " must be positive");
		timeout = Duration.ofSeconds(timeoutSeconds);

		isHubTemplated = TemplateUtils.containsTemplate(hub);
		isGroupTemplated = TemplateUtils.containsTemplate(group);
		httpClient = AzureUtils.createHttpClient(tls, timeout, AzureUtils.getResponseTimeout(configuration));

		webPubSubClientBuilder = new WebPubSubServiceClientBuilder()
			.hub(hub)
			.httpClient(httpClient);

		AzureUtils.authenticate(authenticationType, configuration, CONNECTION_STRING, connectionString,
			value -> webPubSubClientBuilder.connectionString(value),
			credential -> webPubSubClientBuilder.endpoint(AzureUtils.requireEndpoint(endpoint, authenticationType)).credential(credential));

		// only to verify the connection

		serviceEndpoint = ValidationUtils.isNotBlank(connectionString) ? AzureWebPubSubUtils.getServiceEndpoint(connectionString) : endpoint;
	}
}
