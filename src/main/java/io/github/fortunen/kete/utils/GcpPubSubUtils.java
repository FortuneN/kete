package io.github.fortunen.kete.utils;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.apache.http.HttpStatus;

import com.google.api.client.http.HttpRequestInitializer;
import com.google.api.client.http.HttpResponseException;
import com.google.api.client.http.HttpTransport;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.pubsub.Pubsub;
import com.google.api.services.pubsub.model.PublishRequest;
import com.google.api.services.pubsub.model.PubsubMessage;
import com.google.auth.http.HttpCredentialsAdapter;
import com.google.auth.oauth2.GoogleCredentials;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.TlsMaterial;
import lombok.SneakyThrows;

public final class GcpPubSubUtils {

	private GcpPubSubUtils() {}

	public static HttpTransport createHttpTransport(TlsMaterial tls) {

		ValidationUtils.requireNonNull(tls, "tls is required");

		return tls.isEnabled() ? new NetHttpTransport.Builder().setSslSocketFactory(tls.getKeyStoreAndTrustStoreSSLContext().getSocketFactory()).build() : new NetHttpTransport();
	}

	// both are optional (null): an emulator needs no credentials, and without a timeout the client keeps its own

	public static HttpRequestInitializer createRequestInitializer(GoogleCredentials credentials, Duration timeout) {

		var credentialsAdapter = ValidationUtils.isNotNull(credentials) ? new HttpCredentialsAdapter(credentials) : null;

		return request -> {

			if (ValidationUtils.isNotNull(credentialsAdapter)) {
				credentialsAdapter.initialize(request);
			}

			if (ValidationUtils.isNotNull(timeout)) {
				request.setConnectTimeout(TimeUtils.toMillis(timeout));
				request.setReadTimeout(TimeUtils.toMillis(timeout));
			}
		};
	}

	public static Pubsub createClient(HttpTransport httpTransport, String url, HttpRequestInitializer requestInitializer) {
		return new Pubsub.Builder(httpTransport, GsonFactory.getDefaultInstance(), requestInitializer).setApplicationName(Constants.ID).setRootUrl(url + "/").build();
	}

	// a missing permission to read is no problem: Google has answered, and publishing needs another one

	@SneakyThrows
	public static void verifyTopic(Pubsub pubsub, String topicPath) {

		ValidationUtils.requireNonNull(pubsub, "pubsub is required");

		try {
			pubsub.projects().topics().get(topicPath).execute();
		} catch (HttpResponseException exception) {
			requireForbidden(exception);
		}
	}

	@SneakyThrows
	public static void verifyProject(Pubsub pubsub, String project) {

		ValidationUtils.requireNonNull(pubsub, "pubsub is required");

		try {
			pubsub.projects().topics().list("projects/" + project).setPageSize(1).execute();
		} catch (HttpResponseException exception) {
			requireForbidden(exception);
		}
	}

	// the ordering key is optional (null)

	public static PubsubMessage createMessage(byte[] body, Map<String, String> attributes, String orderingKey) {

		var message = new PubsubMessage().encodeData(body).setAttributes(attributes);

		if (ValidationUtils.isNotNull(orderingKey)) {
			message.setOrderingKey(orderingKey);
		}

		return message;
	}

	@SneakyThrows
	public static void publish(Pubsub pubsub, String topicPath, PubsubMessage message) {

		ValidationUtils.requireNonNull(pubsub, "pubsub is required");
		ValidationUtils.requireNonNull(message, "message is required");

		var response = pubsub.projects().topics().publish(topicPath, new PublishRequest().setMessages(List.of(message))).execute();

		ValidationUtils.requireTrue(ValidationUtils.isNotNull(response) && ValidationUtils.isNotNullOrEmpty(response.getMessageIds()), () -> new IOException("GCP Pub/Sub publish failed: no message IDs returned"));
	}

	private static void requireForbidden(HttpResponseException exception) {
		ValidationUtils.requireTrue(exception.getStatusCode() == HttpStatus.SC_FORBIDDEN, () -> exception);
	}
}
