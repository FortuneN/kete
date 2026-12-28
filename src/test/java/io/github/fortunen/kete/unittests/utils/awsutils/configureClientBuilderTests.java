package io.github.fortunen.kete.unittests.utils.awsutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.time.Duration;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.testutils.RecordingHttpServer;
import io.github.fortunen.kete.testutils.SilentServer;
import io.github.fortunen.kete.utils.AwsUtils;
import software.amazon.awssdk.auth.credentials.AnonymousCredentialsProvider;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.exception.ApiCallAttemptTimeoutException;
import software.amazon.awssdk.core.exception.ApiCallTimeoutException;
import software.amazon.awssdk.http.SdkHttpClient;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.kinesis.KinesisClient;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.SqsClientBuilder;

public class configureClientBuilderTests {

	private static final String REGION = "eu-west-1";
	private static final Duration TIMEOUT = Duration.ofSeconds(7);
	private static final TlsMaterial NO_TLS = TlsMaterial.builder().build();
	private static final AwsCredentialsProvider CREDENTIALS = StaticCredentialsProvider.create(AwsBasicCredentials.create("AKIDEXAMPLE", "secret"));

	@Test
	public void shouldConfigureTheGivenBuilder() {

		// arrange

		var builder = SqsClient.builder();

		// act

		var result = AwsUtils.configureClientBuilder(builder, REGION, CREDENTIALS, "http://localstack:4566/base", TIMEOUT, NO_TLS);

		// assert

		assertThat(result).isSameAs(builder);

		try (var client = result.build()) {

			var configuration = client.serviceClientConfiguration();

			assertThat(configuration.region()).isEqualTo(Region.EU_WEST_1);
			assertThat(configuration.credentialsProvider()).isSameAs(CREDENTIALS);
			assertThat(configuration.endpointOverride()).contains(URI.create("http://localstack:4566/base"));
			assertThat(configuration.overrideConfiguration().apiCallTimeout()).contains(TIMEOUT);
			assertThat(configuration.overrideConfiguration().apiCallAttemptTimeout()).contains(TIMEOUT);
		}
	}

	@Test
	public void shouldTalkToTheRealAwsWithoutAnEndpointUrl() {

		for (var endpointUrl : new String[] { null, "", " \t" }) {

			// act

			var result = AwsUtils.configureClientBuilder(KinesisClient.builder(), REGION, CREDENTIALS, endpointUrl, TIMEOUT, NO_TLS);

			// assert

			try (var client = result.build()) {
				assertThat(client.serviceClientConfiguration().endpointOverride()).isEmpty();
			}
		}
	}

	@Test
	public void shouldLimitConnectingAndReadingToTheTimeout() {

		// arrange

		var clientBuilder = mock(SqsClientBuilder.class, RETURNS_SELF);
		var httpClient = mock(SdkHttpClient.class);
		var httpClientBuilder = mock(UrlConnectionHttpClient.Builder.class, RETURNS_SELF);

		when(httpClientBuilder.build()).thenReturn(httpClient);

		try (var httpClients = mockStatic(UrlConnectionHttpClient.class)) {

			httpClients.when(UrlConnectionHttpClient::builder).thenReturn(httpClientBuilder);

			// act

			AwsUtils.configureClientBuilder(clientBuilder, REGION, CREDENTIALS, "", TIMEOUT, NO_TLS);
		}

		// assert

		verify(httpClientBuilder).socketTimeout(TIMEOUT);
		verify(httpClientBuilder).connectionTimeout(TIMEOUT);
		verify(httpClientBuilder, never()).tlsTrustManagersProvider(any());
		verify(httpClientBuilder, never()).tlsKeyManagersProvider(any());
		verify(clientBuilder).httpClient(httpClient);
		verify(clientBuilder, never()).endpointOverride(any());
	}

	@Test
	public void shouldSignRequestsForTheRegionWithTheCredentials() throws Exception {

		// arrange

		try (var server = new RecordingHttpServer(200, "application/x-amz-json-1.0", "{}")) {

			// act

			try (var client = AwsUtils.configureClientBuilder(SqsClient.builder(), REGION, CREDENTIALS, server.getUrl(), TIMEOUT, NO_TLS).build()) {
				client.listQueues();
			}

			// assert

			assertThat(server.getRequests()).hasSize(1);

			var request = server.getRequests().getFirst();

			assertThat(request.method()).isEqualTo("POST");
			assertThat(request.header("X-Amz-Target")).isEqualTo("AmazonSQS.ListQueues");
			assertThat(request.header("Authorization")).matches("AWS4-HMAC-SHA256 Credential=AKIDEXAMPLE/\\d{8}/eu-west-1/sqs/aws4_request, .*");
		}
	}

	@Test
	public void shouldStopWaitingForAServerThatNeverAnswers() throws Exception {

		// arrange

		try (var server = new SilentServer(); var client = AwsUtils.configureClientBuilder(SqsClient.builder(), REGION, AnonymousCredentialsProvider.create(), "http://" + server.getHost() + ":" + server.getPort(), Duration.ofMillis(300), NO_TLS).build()) {

			// act

			var thrown = catchThrowable(() -> client.listQueues());

			// assert

			assertThat(thrown).isInstanceOfAny(ApiCallTimeoutException.class, ApiCallAttemptTimeoutException.class);
			assertThat(server.getAcceptedConnections()).isPositive();
		}
	}

	@Test
	public void shouldThrowWhenTheClientBuilderIsNull() {

		// act

		var thrown = catchThrowable(() -> AwsUtils.configureClientBuilder((SqsClientBuilder) null, REGION, CREDENTIALS, "", TIMEOUT, NO_TLS));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("clientBuilder is required");
	}

	@Test
	public void shouldThrowWhenTheTlsMaterialIsNull() {

		// act

		var thrown = catchThrowable(() -> AwsUtils.configureClientBuilder(SqsClient.builder(), REGION, CREDENTIALS, "", TIMEOUT, null));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("tls is required");
	}

	@Test
	public void shouldThrowWhenTheRegionIsNullOrBlank() {

		// act

		var thrownForNull = catchThrowable(() -> AwsUtils.configureClientBuilder(SqsClient.builder(), null, CREDENTIALS, "", TIMEOUT, NO_TLS));
		var thrownForBlank = catchThrowable(() -> AwsUtils.configureClientBuilder(SqsClient.builder(), " ", CREDENTIALS, "", TIMEOUT, NO_TLS));

		// assert

		assertThat(thrownForNull).isExactlyInstanceOf(NullPointerException.class).hasMessageContaining("region");
		assertThat(thrownForBlank).isExactlyInstanceOf(IllegalArgumentException.class).hasMessageContaining("region");
	}

	@Test
	public void shouldThrowWhenTheEndpointUrlIsMalformed() {

		// act

		var thrown = catchThrowable(() -> AwsUtils.configureClientBuilder(SqsClient.builder(), REGION, CREDENTIALS, "http://local stack:4566", TIMEOUT, NO_TLS));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalArgumentException.class).hasMessageContaining("http://local stack:4566");
	}

	@Test
	public void shouldThrowWhenTheTimeoutIsZeroOrNegative() {

		for (var timeout : new Duration[] { Duration.ZERO, Duration.ofSeconds(-1) }) {

			// act

			var thrown = catchThrowable(() -> AwsUtils.configureClientBuilder(SqsClient.builder(), REGION, CREDENTIALS, "", timeout, NO_TLS));

			// assert

			assertThat(thrown).isExactlyInstanceOf(IllegalArgumentException.class);
		}
	}
}
