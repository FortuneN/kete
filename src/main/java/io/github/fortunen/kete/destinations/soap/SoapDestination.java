package io.github.fortunen.kete.destinations.soap;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.time.Duration;
import java.util.Map;
import java.util.Set;

import io.github.fortunen.kete.Component;
import io.github.fortunen.kete.Destination;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.OAuthMaterial;
import io.github.fortunen.kete.utils.HttpEndpointUtils;
import io.github.fortunen.kete.utils.SoapUtils;
import io.github.fortunen.kete.utils.TemplateUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.SneakyThrows;

@Data
@Component(name = "soap")
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true, exclude = {"authHeaderValue"})
public class SoapDestination extends Destination<SoapDestinationConfig> {

	public static final String MESSAGE_HEADER_CONTENT_TYPE = HttpEndpointUtils.MESSAGE_HEADER_CONTENT_TYPE;
	public static final String MESSAGE_HEADER_EVENT_TYPE = HttpEndpointUtils.MESSAGE_HEADER_EVENT_TYPE;
	public static final String MESSAGE_HEADER_EVENT_KIND = HttpEndpointUtils.MESSAGE_HEADER_EVENT_KIND;

	private String url;
	private Duration timeout;
	private OAuthMaterial oauth;
	private HttpClient httpClient;
	private boolean isUrlTemplated;
	private boolean isOauthEnabled;
	private String authHeaderName;
	private String authHeaderValue;
	private String soapAction;
	private String soapNamespace;
	private String soapContentType;
	private Set<Map.Entry<String, String>> customHeaders;

	@Override
	@SneakyThrows
	public void doInitialize() {

		ValidationUtils.requireNonNull(config, "config is required");

		url = config.getUrl();
		oauth = config.getOauth();
		timeout = config.getTimeout();
		isUrlTemplated = config.isUrlTemplated();
		isOauthEnabled = config.isOauthEnabled();
		authHeaderName = config.getAuthHeaderName();
		authHeaderValue = config.getAuthHeaderValue();
		httpClient = config.getClientBuilder().build();
		customHeaders = config.getFilteredCustomHeaders();
		soapAction = config.getSoapAction();
		soapNamespace = config.getSoapNamespace();
		soapContentType = config.getSoapContentType();

		// verify connection (templated URLs are only known per event)

		if (!isUrlTemplated) {
			HttpEndpointUtils.verifyConnection(httpClient, config.getScheme() + "://" + config.getHost() + ":" + config.getPort(), timeout);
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

		var actualUrl = isUrlTemplated ? TemplateUtils.substitute(url, message) : url;
		var payload = encodePayload(SoapUtils.createEnvelope(soapNamespace, message.eventBody()));
		var requestBuilder = HttpEndpointUtils.createRequestBuilder(actualUrl, timeout);

		HttpEndpointUtils.addAuthentication(requestBuilder, isOauthEnabled ? oauth : null, authHeaderName, authHeaderValue);
		HttpEndpointUtils.addHeaders(requestBuilder, customHeaders, message, soapContentType);
		HttpEndpointUtils.addEncodingHeaders(requestBuilder, config.getContentEncodingName(), config.getContentTransferEncodingName());

		if (ValidationUtils.isNotNull(soapAction)) {
			requestBuilder.header(SoapUtils.ACTION_HEADER, soapAction);
		}

		HttpEndpointUtils.send(httpClient, requestBuilder.POST(HttpRequest.BodyPublishers.ofByteArray(payload)).build());
	}

	@Override
	public void close() {
		ValidationUtils.tryClose(httpClient, "httpClient");
	}
}
