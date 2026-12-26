package io.github.fortunen.kete.unittests.destinationconfigs.awskinesisdestinationconfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import software.amazon.awssdk.http.SdkHttpClient;
import software.amazon.awssdk.http.TlsKeyManagersProvider;
import software.amazon.awssdk.http.TlsTrustManagersProvider;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;

import io.github.fortunen.kete.destinations.awskinesis.AwsKinesisDestinationConfig;

public class initializeTests {

	private static final String VALID_ENDPOINT_URL = "http://localhost:4566";
	private static final String VALID_REGION = "us-east-1";

	private Map<String, Object> minimalConfig() {
		var map = new HashMap<String, Object>();
		map.put("kind", "aws-kinesis");
		map.put("stream", "test-stream");
		map.put("partition-key", "${eventType}");
		map.put("region", VALID_REGION);
		map.put("endpoint-url", VALID_ENDPOINT_URL);
		return map;
	}

	private Map<String, Object> minimalRealAwsConfig() {
		var map = new HashMap<String, Object>();
		map.put("kind", "aws-kinesis");
		map.put("stream", "test-stream");
		map.put("partition-key", "${eventType}");
		map.put("region", VALID_REGION);
		map.put("authentication-type", "access-key");
		map.put("access-key-id", "AKIAIOSFODNN7EXAMPLE");
		map.put("secret-access-key", "wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY");
		return map;
	}

	// =========================================================================
	// Required Fields - Stream
	// =========================================================================

	@Test
	public void shouldThrowWhenStreamIsMissing() {

		// arrange

		var map = minimalConfig();
		map.remove("stream");
		var config = new AwsKinesisDestinationConfig();
		config.setConfiguration(new MapConfiguration(map));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("'stream' is required for aws-kinesis destinations");
	}

	@Test
	public void shouldThrowWhenStreamIsEmpty() {

		// arrange

		var map = minimalConfig();
		map.put("stream", "");
		var config = new AwsKinesisDestinationConfig();
		config.setConfiguration(new MapConfiguration(map));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("'stream' is required for aws-kinesis destinations");
	}

	@Test
	public void shouldThrowWhenStreamIsBlank() {

		// arrange

		var map = minimalConfig();
		map.put("stream", "   ");
		var config = new AwsKinesisDestinationConfig();
		config.setConfiguration(new MapConfiguration(map));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("'stream' is required for aws-kinesis destinations");
	}

	// =========================================================================
	// Required Fields - Partition Key
	// =========================================================================

	@Test
	public void shouldThrowWhenPartitionKeyIsMissing() {

		// arrange

		var map = minimalConfig();
		map.remove("partition-key");
		var config = new AwsKinesisDestinationConfig();
		config.setConfiguration(new MapConfiguration(map));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("'partition-key' is required for aws-kinesis destinations");
	}

	@Test
	public void shouldThrowWhenPartitionKeyIsEmpty() {

		// arrange

		var map = minimalConfig();
		map.put("partition-key", "");
		var config = new AwsKinesisDestinationConfig();
		config.setConfiguration(new MapConfiguration(map));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("'partition-key' is required for aws-kinesis destinations");
	}

	@Test
	public void shouldThrowWhenPartitionKeyIsBlank() {

		// arrange

		var map = minimalConfig();
		map.put("partition-key", "   ");
		var config = new AwsKinesisDestinationConfig();
		config.setConfiguration(new MapConfiguration(map));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("'partition-key' is required for aws-kinesis destinations");
	}

	// =========================================================================
	// Required Fields - Region
	// =========================================================================

	@Test
	public void shouldThrowWhenRegionIsMissing() {

		// arrange

		var map = minimalConfig();
		map.remove("region");
		var config = new AwsKinesisDestinationConfig();
		config.setConfiguration(new MapConfiguration(map));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("region is required — set the 'region' config property or the AWS_REGION / AWS_DEFAULT_REGION environment variable");
	}

	// =========================================================================
	// Authentication Type - Optional
	// =========================================================================

	@Test
	public void shouldAllowOmittedAuthenticationTypeWhenEndpointUrlIsSet() {

		// arrange

		var map = minimalConfig();
		var config = new AwsKinesisDestinationConfig();
		config.setConfiguration(new MapConfiguration(map));

		// act

		config.initialize();

		// assert

		assertThat(config.getStream()).isEqualTo("test-stream");
	}

	// =========================================================================
	// Defaults
	// =========================================================================

	@Test
	public void shouldUseDefaultTimeoutSeconds() {

		// arrange

		var map = minimalConfig();
		var config = new AwsKinesisDestinationConfig();
		config.setConfiguration(new MapConfiguration(map));

		// act

		config.initialize();

		// assert

		assertThat(config.getTimeoutSeconds()).isEqualTo(AwsKinesisDestinationConfig.DEFAULT_TIMEOUT_SECONDS);
		assertThat(config.getTimeout()).isEqualTo(Duration.ofSeconds(AwsKinesisDestinationConfig.DEFAULT_TIMEOUT_SECONDS));
	}

	// =========================================================================
	// Custom Configuration
	// =========================================================================

	@Test
	public void shouldUseCustomTimeoutSeconds() {

		// arrange

		var map = minimalConfig();
		map.put("timeout-seconds", 30);
		var config = new AwsKinesisDestinationConfig();
		config.setConfiguration(new MapConfiguration(map));

		// act

		config.initialize();

		// assert

		assertThat(config.getTimeoutSeconds()).isEqualTo(30);
		assertThat(config.getTimeout()).isEqualTo(Duration.ofSeconds(30));
	}

	@Test
	public void shouldTrimStream() {

		// arrange

		var map = minimalConfig();
		map.put("stream", "  test-stream  ");
		var config = new AwsKinesisDestinationConfig();
		config.setConfiguration(new MapConfiguration(map));

		// act

		config.initialize();

		// assert

		assertThat(config.getStream()).isEqualTo("test-stream");
	}

	// =========================================================================
	// Validation - Timeout
	// =========================================================================

	@Test
	public void shouldThrowWhenTimeoutSecondsIsZero() {

		// arrange

		var map = minimalConfig();
		map.put("timeout-seconds", 0);
		var config = new AwsKinesisDestinationConfig();
		config.setConfiguration(new MapConfiguration(map));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("timeout-seconds must be positive");
	}

	@Test
	public void shouldThrowWhenTimeoutSecondsIsNegative() {

		// arrange

		var map = minimalConfig();
		map.put("timeout-seconds", -1);
		var config = new AwsKinesisDestinationConfig();
		config.setConfiguration(new MapConfiguration(map));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("timeout-seconds must be positive");
	}

	// =========================================================================
	// Validation - Endpoint URL
	// =========================================================================

	@Test
	public void shouldThrowWhenEndpointUrlIsInvalid() {

		// arrange

		var map = minimalConfig();
		map.put("endpoint-url", "not-a-url");
		var config = new AwsKinesisDestinationConfig();
		config.setConfiguration(new MapConfiguration(map));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("endpoint-url must be a valid absolute URL");
	}

	// =========================================================================
	// Cross-Destination Property Rejection
	// =========================================================================

	@Test
	public void shouldThrowWhenQueueIsSet() {

		// arrange

		var map = minimalConfig();
		map.put("queue", "some-queue");
		var config = new AwsKinesisDestinationConfig();
		config.setConfiguration(new MapConfiguration(map));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("'queue' cannot be set for aws-kinesis destinations");
	}

	@Test
	public void shouldThrowWhenTopicIsSet() {

		// arrange

		var map = minimalConfig();
		map.put("topic", "some-topic");
		var config = new AwsKinesisDestinationConfig();
		config.setConfiguration(new MapConfiguration(map));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("'topic' cannot be set for aws-kinesis destinations");
	}

	@Test
	public void shouldThrowWhenSubjectIsSet() {

		// arrange

		var map = minimalConfig();
		map.put("subject", "some-subject");
		var config = new AwsKinesisDestinationConfig();
		config.setConfiguration(new MapConfiguration(map));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("'subject' cannot be set for aws-kinesis destinations");
	}

	@Test
	public void shouldThrowWhenMessageGroupIdIsSet() {

		// arrange

		var map = minimalConfig();
		map.put("message-group-id", "some-group");
		var config = new AwsKinesisDestinationConfig();
		config.setConfiguration(new MapConfiguration(map));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("'message-group-id' cannot be set for aws-kinesis destinations");
	}

	@Test
	public void shouldThrowWhenMessageDeduplicationIdIsSet() {

		// arrange

		var map = minimalConfig();
		map.put("message-deduplication-id", "some-dedup-id");
		var config = new AwsKinesisDestinationConfig();
		config.setConfiguration(new MapConfiguration(map));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("'message-deduplication-id' cannot be set for aws-kinesis destinations");
	}

	// =========================================================================
	// Pre-computed Fields
	// =========================================================================

	@Test
	public void shouldSetKinesisClientBuilder() {

		// arrange

		var map = minimalConfig();
		var config = new AwsKinesisDestinationConfig();
		config.setConfiguration(new MapConfiguration(map));

		// act

		config.initialize();

		// assert

		assertThat(config.getKinesisClientBuilder()).isNotNull();
	}

	@Test
	public void shouldDetectTemplatedStream() {

		// arrange

		var map = minimalConfig();
		map.put("stream", "events-${realm}");
		var config = new AwsKinesisDestinationConfig();
		config.setConfiguration(new MapConfiguration(map));

		// act

		config.initialize();

		// assert

		assertThat(config.isStreamTemplated()).isTrue();
	}

	@Test
	public void shouldDetectNonTemplatedStream() {

		// arrange

		var map = minimalConfig();
		var config = new AwsKinesisDestinationConfig();
		config.setConfiguration(new MapConfiguration(map));

		// act

		config.initialize();

		// assert

		assertThat(config.isStreamTemplated()).isFalse();
	}

	@Test
	public void shouldDetectTemplatedPartitionKey() {

		// arrange

		var map = minimalConfig();
		var config = new AwsKinesisDestinationConfig();
		config.setConfiguration(new MapConfiguration(map));

		// act

		config.initialize();

		// assert

		assertThat(config.isPartitionKeyTemplated()).isTrue();
	}

	@Test
	public void shouldDetectNonTemplatedPartitionKey() {

		// arrange

		var map = minimalConfig();
		map.put("partition-key", "static-key");
		var config = new AwsKinesisDestinationConfig();
		config.setConfiguration(new MapConfiguration(map));

		// act

		config.initialize();

		// assert

		assertThat(config.isPartitionKeyTemplated()).isFalse();
	}

	// =========================================================================
	// Authentication Type - Access Key
	// =========================================================================

	@Test
	public void shouldAcceptAccessKeyAuth() {

		// arrange

		var map = minimalRealAwsConfig();
		var config = new AwsKinesisDestinationConfig();
		config.setConfiguration(new MapConfiguration(map));

		// act

		config.initialize();

		// assert

		assertThat(config.getAuthenticationType()).isEqualTo("access-key");
		assertThat(config.getKinesisClientBuilder()).isNotNull();
	}

	// =========================================================================
	// Authentication Type - Cross-Contamination
	// =========================================================================

	@Test
	public void shouldThrowWhenAccessKeyAuthHasCredentialsFilePath() {

		// arrange

		var map = minimalRealAwsConfig();
		map.put("credentials-file-path", "/some/path");
		var config = new AwsKinesisDestinationConfig();
		config.setConfiguration(new MapConfiguration(map));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("'credentials-file-path' cannot be set when authentication-type is 'access-key'");
	}

	// =========================================================================
	// Authentication Type - Unknown
	// =========================================================================

	@Test
	public void shouldThrowWhenAuthenticationTypeIsUnknown() {

		// arrange

		var map = minimalConfig();
		map.remove("endpoint-url");
		map.put("authentication-type", "unknown-auth");
		var config = new AwsKinesisDestinationConfig();
		config.setConfiguration(new MapConfiguration(map));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessage("Unknown authentication-type: 'unknown-auth'");
	}

	// =========================================================================
	// TLS
	// =========================================================================

	@Test
	public void shouldConnectWithConfiguredTls() {

		try (var httpClients = mockStatic(UrlConnectionHttpClient.class)) {

			// arrange

			var keyManagers = ArgumentCaptor.forClass(TlsKeyManagersProvider.class);
			var trustManagers = ArgumentCaptor.forClass(TlsTrustManagersProvider.class);
			var httpClientBuilder = mock(UrlConnectionHttpClient.Builder.class, RETURNS_SELF);
			when(httpClientBuilder.build()).thenReturn(mock(SdkHttpClient.class));
			httpClients.when(UrlConnectionHttpClient::builder).thenReturn(httpClientBuilder);

			var configMap = minimalConfig();
			configMap.put("tls.enabled", true);

			var config = new AwsKinesisDestinationConfig();
			config.setConfiguration(new MapConfiguration(configMap));

			// act

			config.initialize();

			// assert

			verify(httpClientBuilder).tlsKeyManagersProvider(keyManagers.capture());
			verify(httpClientBuilder).tlsTrustManagersProvider(trustManagers.capture());
			assertThat(keyManagers.getValue().keyManagers()).isNotEmpty().isEqualTo(config.getTls().getKeyManagerFactory().getKeyManagers());
			assertThat(trustManagers.getValue().trustManagers()).isNotEmpty().isEqualTo(config.getTls().getTrustManagerFactory().getTrustManagers());
		}
	}
}
