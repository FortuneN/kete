package io.github.fortunen.kete.destinations.azurestoragequeue;

import java.time.Duration;

import com.azure.core.http.HttpClient;
import com.azure.storage.queue.QueueClientBuilder;
import com.azure.storage.queue.QueueMessageEncoding;

import io.github.fortunen.kete.DestinationConfig;
import io.github.fortunen.kete.utils.AzureStorageQueueUtils;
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
public class AzureStorageQueueDestinationConfig extends DestinationConfig {

	public static final String QUEUE = "queue";
	public static final String ENDPOINT = AzureUtils.ENDPOINT;
	public static final int DEFAULT_TIMEOUT_SECONDS = 10;
	public static final String MESSAGE_TTL = "message-ttl";
	public static final String TIMEOUT_SECONDS = "timeout-seconds";
	public static final String CONNECTION_STRING = AzureUtils.CONNECTION_STRING;

	private String queue;
	private int messageTtl;
	private Duration timeout;
	private int timeoutSeconds;
	private HttpClient httpClient;
	private String connectionString;
	private boolean isQueueTemplated;
	private String queueServiceEndpoint;
	private Duration messageTtlDuration;
	private QueueClientBuilder queueClientBuilder;

	@Override
	@SneakyThrows
	protected void doInitialize() {

		ValidationUtils.requireNonNull(configuration, "configuration is required");

		connectionString = configuration.getString(CONNECTION_STRING, "").trim();

		AzureUtils.validateAuthentication(authenticationType, CONNECTION_STRING, connectionString);

		var endpoint = configuration.getString(ENDPOINT, "").trim();

		queue = ValidationUtils.requireNonBlank(configuration.getString(QUEUE, "").trim(), QUEUE + " is required");

		// -1 means no expiry, 0 the default of 7 days

		messageTtl = configuration.getInt(MESSAGE_TTL, 0);

		ValidationUtils.requireTrue(messageTtl >= -1, MESSAGE_TTL + " must be -1 or greater");

		timeoutSeconds = ValidationUtils.requirePositive(configuration.getInt(TIMEOUT_SECONDS, DEFAULT_TIMEOUT_SECONDS), TIMEOUT_SECONDS + " must be positive");
		timeout = Duration.ofSeconds(timeoutSeconds);

		isQueueTemplated = TemplateUtils.containsTemplate(queue);
		messageTtlDuration = messageTtl == 0 ? null : Duration.ofSeconds(messageTtl);
		httpClient = AzureUtils.createHttpClient(tls, timeout, AzureUtils.getResponseTimeout(configuration));

		queueClientBuilder = new QueueClientBuilder()
			.messageEncoding(QueueMessageEncoding.BASE64)
			.httpClient(httpClient);

		AzureUtils.authenticate(authenticationType, configuration, CONNECTION_STRING, connectionString,
			value -> queueClientBuilder.connectionString(value),
			credential -> queueClientBuilder.endpoint(AzureUtils.requireEndpoint(endpoint, authenticationType)).credential(credential));

		// only to verify the connection

		queueServiceEndpoint = ValidationUtils.isNotBlank(connectionString) ? AzureStorageQueueUtils.getServiceEndpoint(connectionString) : endpoint;
	}
}
