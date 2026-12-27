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

		// connection-string (conditional)

		connectionString = configuration.getString(CONNECTION_STRING, "").trim();

		// authentication-type (optional)

		AzureUtils.validateAuthentication(authenticationType, CONNECTION_STRING, connectionString);

		// endpoint (required for managed-identity / default-azure-credential)

		var endpoint = configuration.getString(ENDPOINT, "").trim();

		// queue

		queue = ValidationUtils.requireNonBlank(configuration.getString(QUEUE, "").trim(), QUEUE + " is required");

		// message-ttl (optional — -1 means no expiry, 0 means default 7 days)

		messageTtl = configuration.getInt(MESSAGE_TTL, 0);

		ValidationUtils.requireTrue(messageTtl >= -1, MESSAGE_TTL + " must be -1 or greater");

		// timeout-seconds

		timeoutSeconds = ValidationUtils.requirePositive(configuration.getInt(TIMEOUT_SECONDS, DEFAULT_TIMEOUT_SECONDS), TIMEOUT_SECONDS + " must be positive");

		// timeout

		timeout = Duration.ofSeconds(timeoutSeconds);

		// precomputed fields

		isQueueTemplated = TemplateUtils.containsTemplate(queue);
		messageTtlDuration = messageTtl == 0 ? null : Duration.ofSeconds(messageTtl);

		// Azure HTTP client (with optional TLS)

		httpClient = AzureUtils.createHttpClient(tls, timeout, AzureUtils.getResponseTimeout(configuration));

		// Queue client builder (destination calls .queueName(name).buildClient())

		queueClientBuilder = new QueueClientBuilder()
			.messageEncoding(QueueMessageEncoding.BASE64)
			.httpClient(httpClient);

		AzureUtils.authenticate(authenticationType, configuration, CONNECTION_STRING, connectionString,
			value -> queueClientBuilder.connectionString(value),
			credential -> queueClientBuilder.endpoint(AzureUtils.requireEndpoint(endpoint, authenticationType)).credential(credential));

		// queue service endpoint (for connection verification)

		queueServiceEndpoint = ValidationUtils.isNotBlank(connectionString) ? AzureStorageQueueUtils.getServiceEndpoint(connectionString) : endpoint;
	}
}
