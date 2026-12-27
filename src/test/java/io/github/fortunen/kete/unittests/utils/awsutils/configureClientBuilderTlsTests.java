package io.github.fortunen.kete.unittests.utils.awsutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Duration;

import javax.net.ssl.SSLException;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.testutils.RecordingHttpServer;
import io.github.fortunen.kete.utils.AwsUtils;
import software.amazon.awssdk.auth.credentials.AnonymousCredentialsProvider;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.sqs.SqsClient;

public class configureClientBuilderTlsTests {

	private TlsMaterial createTls(String serverHostName) {
		return TlsMaterial.builder().withEnabled(true).withKeyPassword("changeit").withServerHostNames(new String[] { serverHostName }).build();
	}

	private RecordingHttpServer startServer(TlsMaterial tls) throws Exception {
		return new RecordingHttpServer(tls, 200, "application/x-amz-json-1.0", "{\"QueueUrls\":[\"https://sqs.example/1/events\"]}");
	}

	private SqsClient createClient(RecordingHttpServer server, TlsMaterial tls) {
		return AwsUtils.configureClientBuilder(SqsClient.builder(), "eu-west-1", AnonymousCredentialsProvider.create(), server.getUrl(), Duration.ofSeconds(10), tls).build();
	}

	@Test
	public void shouldTrustTheTrustStoreAndPresentTheClientCertificate() throws Exception {

		// arrange

		var tls = createTls("127.0.0.1");

		try (var server = startServer(tls); var client = createClient(server, tls)) {

			// act

			var result = client.listQueues();

			// assert

			assertThat(result.queueUrls()).containsExactly("https://sqs.example/1/events");
			assertThat(server.getRequests()).hasSize(1);
			assertThat(server.getRequests().getFirst().clientName()).isEqualTo("CN=Test Client");
		}
	}

	@Test
	public void shouldPresentNoClientCertificateWithoutKeyManagers() throws Exception {

		// arrange

		var serverTls = createTls("127.0.0.1");
		var clientTls = mock(TlsMaterial.class);

		when(clientTls.isEnabled()).thenReturn(true);
		when(clientTls.getTrustManagerFactory()).thenReturn(serverTls.getTrustManagerFactory());

		try (var server = startServer(serverTls); var client = createClient(server, clientTls)) {

			// act

			client.listQueues();

			// assert

			assertThat(server.getRequests()).hasSize(1);
			assertThat(server.getRequests().getFirst().clientName()).isNull();
		}
	}

	@Test
	public void shouldNotTrustAServerThatIsNotInTheTrustStore() throws Exception {

		// arrange

		try (var server = startServer(createTls("127.0.0.1")); var client = createClient(server, createTls("127.0.0.1"))) {

			// act

			var thrown = catchThrowable(() -> client.listQueues());

			// assert

			assertThat(thrown).isInstanceOf(SdkClientException.class).hasCauseInstanceOf(SSLException.class);
			assertThat(server.getRequests()).isEmpty();
		}
	}

	@Test
	public void shouldNotTrustACertificateForAnotherHost() throws Exception {

		// arrange

		var tls = createTls("sqs.example");

		try (var server = startServer(tls); var client = createClient(server, tls)) {

			// act

			var thrown = catchThrowable(() -> client.listQueues());

			// assert

			assertThat(thrown).isInstanceOf(SdkClientException.class).hasCauseInstanceOf(SSLException.class);
			assertThat(server.getRequests()).isEmpty();
		}
	}

	@Test
	public void shouldIgnoreTheTlsMaterialWhenItIsNotEnabled() throws Exception {

		// arrange - without it, Java's own authorities decide, and they do not know the server

		var serverTls = createTls("127.0.0.1");
		var clientTls = mock(TlsMaterial.class);

		when(clientTls.getTrustManagerFactory()).thenReturn(serverTls.getTrustManagerFactory());
		when(clientTls.getKeyManagerFactory()).thenReturn(serverTls.getKeyManagerFactory());

		try (var server = startServer(serverTls); var client = createClient(server, clientTls)) {

			// act

			var thrown = catchThrowable(() -> client.listQueues());

			// assert

			assertThat(thrown).isInstanceOf(SdkClientException.class).hasCauseInstanceOf(SSLException.class);
			assertThat(server.getRequests()).isEmpty();
		}
	}
}
