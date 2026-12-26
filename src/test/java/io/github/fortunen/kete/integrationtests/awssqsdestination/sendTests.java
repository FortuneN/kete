package io.github.fortunen.kete.integrationtests.awssqsdestination;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.fortunen.kete.TlsMaterial;
import uk.org.webcompere.systemstubs.environment.EnvironmentVariables;

public class sendTests extends TestBase {

	@Test
	public void shouldSend_NonTls() throws Exception {

		// arrange

		startLocalStack();
		createQueue("my-queue");
		configureDestination("my-queue");
		destination.initialize();

		var message = createMessage(
			"test-event-id", "LOGIN", "application/json",
			"{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8)
		);

		// act

		destination.send(message);

		// assert - read from LocalStack SQS to verify the message was sent

		var body = receiveMessage("my-queue");
		assertThat(body).isEqualTo("{\"type\":\"LOGIN\"}");
	}

	@Test
	public void shouldSend_Tls() throws Exception {

		// arrange

		var tls = TlsMaterial.builder()
			.withEnabled(true)
			.withTrustStorePassword("changeit").withKeyStorePassword("changeit").withKeyPassword("changeit")
			.withServerHostNames(new String[] { "localhost", "127.0.0.1", "host.docker.internal", "kubernetes.docker.internal" })
			.build();

		startLocalStackWithTls(tls);
		createQueue("my-queue");
		configureDestinationWithTls("my-queue", tls);
		destination.initialize();

		var message = createMessage(
			"test-event-id", "LOGIN", "application/json",
			"{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8)
		);

		// act

		destination.send(message);

		// assert - read directly from LocalStack (plain HTTP) to verify

		var body = receiveMessage("my-queue");
		assertThat(body).isEqualTo("{\"type\":\"LOGIN\"}");
	}

	@Test
	public void shouldSend_mTls() throws Exception {

		// arrange

		var tls = TlsMaterial.builder()
			.withEnabled(true)
			.withTrustStorePassword("changeit").withKeyStorePassword("changeit").withKeyPassword("changeit")
			.withServerHostNames(new String[] { "localhost", "127.0.0.1", "host.docker.internal", "kubernetes.docker.internal" })
			.build();

		startLocalStackWithTls(tls);
		createQueue("my-queue");
		configureDestinationWithMtls("my-queue", tls);
		destination.initialize();

		var message = createMessage(
			"test-event-id", "LOGIN", "application/json",
			"{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8)
		);

		// act

		destination.send(message);

		// assert - read directly from LocalStack (plain HTTP) to verify

		var body = receiveMessage("my-queue");
		assertThat(body).isEqualTo("{\"type\":\"LOGIN\"}");
	}

	@Test
	public void shouldSend_WithWebIdentityToken(@TempDir Path folder) throws Exception {

		// arrange

		startLocalStack("sqs,sts");
		createQueue("my-queue");

		var tokenFile = Files.writeString(folder.resolve("token"), "token-of-the-pod");
		var environment = new EnvironmentVariables(
			"AWS_REGION", REGION,
			"AWS_ENDPOINT_URL_STS", getLocalStackBaseUrl(),
			"AWS_WEB_IDENTITY_TOKEN_FILE", tokenFile.toString(),
			"AWS_ROLE_ARN", "arn:aws:iam::" + ACCOUNT_ID + ":role/keycloak"
		);
		var message = createMessage(
			"test-event-id", "LOGIN", "application/json",
			"{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8)
		);

		// act

		environment.execute(() -> {
			configureDestination("my-queue", Map.of("authentication-type", "web-identity-token"));
			destination.initialize();
			destination.send(message);
		});

		// assert

		assertThat(receiveMessage("my-queue")).isEqualTo("{\"type\":\"LOGIN\"}");
		assertThat(localstack.getLogs()).contains("sts.AssumeRoleWithWebIdentity => 200");
	}
}
