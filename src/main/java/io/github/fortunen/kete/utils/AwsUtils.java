package io.github.fortunen.kete.utils;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import org.apache.commons.configuration2.MapConfiguration;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.TlsMaterial;
import lombok.SneakyThrows;
import software.amazon.awssdk.auth.credentials.AnonymousCredentialsProvider;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.ContainerCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.EnvironmentVariableCredentialsProvider;
import software.amazon.awssdk.auth.credentials.InstanceProfileCredentialsProvider;
import software.amazon.awssdk.auth.credentials.ProfileCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.auth.credentials.WebIdentityTokenFileCredentialsProvider;
import software.amazon.awssdk.awscore.client.builder.AwsClientBuilder;
import software.amazon.awssdk.awscore.client.builder.AwsSyncClientBuilder;
import software.amazon.awssdk.http.SdkHttpClient;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.profiles.ProfileFile;
import software.amazon.awssdk.regions.PartitionMetadata;
import software.amazon.awssdk.regions.Region;

public final class AwsUtils {

	private AwsUtils() {}

	public static final String REGION = "region";
	public static final String FIFO_SUFFIX = ".fifo";
	public static final String ACCOUNT_ID = "account-id";
	public static final String ENDPOINT_URL = "endpoint-url";
	public static final String ACCESS_KEY_ID = "access-key-id";
	public static final String SECRET_ACCESS_KEY = "secret-access-key";
	public static final String MESSAGE_GROUP_ID = "message-group-id";
	public static final String CREDENTIALS_PROFILE = "credentials-profile";
	public static final String CREDENTIALS_FILE_PATH = "credentials-file-path";
	public static final String CREDENTIALS_FILE_TEXT = "credentials-file-text";
	public static final String CREDENTIALS_FILE_BASE64 = "credentials-file-base64";
	public static final String DEFAULT_EMULATOR_ACCOUNT_ID = "000000000000";

	// --- region resolution ---

	public static String resolveRegion(MapConfiguration configuration) {

		var configRegion = configuration.getString(REGION, "").trim();

		if (ValidationUtils.isNotBlank(configRegion)) {
			return configRegion;
		}

		var envRegion = System.getenv("AWS_REGION");

		if (ValidationUtils.isNotBlank(envRegion)) {
			return envRegion;
		}

		return System.getenv("AWS_DEFAULT_REGION");
	}

	public static String requireRegion(MapConfiguration configuration) {
		return ValidationUtils.requireNonBlank(resolveRegion(configuration), "region is required — set the 'region' config property or the AWS_REGION / AWS_DEFAULT_REGION environment variable");
	}

	// --- settings that several AWS destinations share ---

	// blank when not configured: the destination then talks to the real AWS

	public static String getEndpointUrl(MapConfiguration configuration) {

		ValidationUtils.requireNonNull(configuration, "configuration is required");

		var endpointUrl = configuration.getString(ENDPOINT_URL, "").trim();

		return ValidationUtils.isBlank(endpointUrl) ? endpointUrl : ValidationUtils.requireValidUrl(endpointUrl, ENDPOINT_URL + " must be a valid absolute URL");
	}

	// only the real AWS needs an account; an emulator gets the one that emulators use

	public static String getAccountId(MapConfiguration configuration, String endpointUrl) {

		ValidationUtils.requireNonNull(configuration, "configuration is required");

		var accountId = configuration.getString(ACCOUNT_ID, "").trim();

		if (ValidationUtils.isBlank(accountId) && ValidationUtils.isNotBlank(endpointUrl)) {
			return DEFAULT_EMULATOR_ACCOUNT_ID;
		}

		return ValidationUtils.requireNonBlank(accountId, ACCOUNT_ID + " is required when connecting to real AWS (" + ENDPOINT_URL + " not set)");
	}

	// a message group belongs to FIFO queues and topics, and to no others

	public static void validateFifo(String kind, String name, String messageGroupId) {

		ValidationUtils.requireNonNull(name, "name is required");

		var isFifo = name.endsWith(FIFO_SUFFIX);
		var hasMessageGroupId = ValidationUtils.isNotBlank(messageGroupId);

		ValidationUtils.requireTrue(!hasMessageGroupId || isFifo, "'" + MESSAGE_GROUP_ID + "' is set but " + kind + " '" + name + "' does not end in '" + FIFO_SUFFIX + "' — FIFO properties require a FIFO " + kind);
		ValidationUtils.requireTrue(!isFifo || hasMessageGroupId, kind + " '" + name + "' is a FIFO " + kind + " but '" + MESSAGE_GROUP_ID + "' is not set — FIFO " + kind + "s require a message group ID");
	}

	// --- authentication-type cross-contamination validation ---

	public static void validateAuthenticationTypeCrossContamination(String authenticationType, MapConfiguration configuration) {

		var reason = "cannot be set when authentication-type is '" + authenticationType + "'";

		switch (authenticationType) {
			case "access-key" -> ConfigurationUtils.requireNotSet(configuration, reason, CREDENTIALS_FILE_PATH, CREDENTIALS_FILE_TEXT, CREDENTIALS_FILE_BASE64);
			case "environment-variables", "instance-metadata", "container-credentials", "default-credentials-chain", "web-identity-token" -> ConfigurationUtils.requireNotSet(configuration, reason, ACCESS_KEY_ID, SECRET_ACCESS_KEY, CREDENTIALS_FILE_PATH, CREDENTIALS_FILE_TEXT, CREDENTIALS_FILE_BASE64);
			case "credentials-file-path" -> ConfigurationUtils.requireNotSet(configuration, reason, ACCESS_KEY_ID, SECRET_ACCESS_KEY, CREDENTIALS_FILE_TEXT, CREDENTIALS_FILE_BASE64);
			case "credentials-file-text" -> ConfigurationUtils.requireNotSet(configuration, reason, ACCESS_KEY_ID, SECRET_ACCESS_KEY, CREDENTIALS_FILE_PATH, CREDENTIALS_FILE_BASE64);
			case "credentials-file-base64" -> ConfigurationUtils.requireNotSet(configuration, reason, ACCESS_KEY_ID, SECRET_ACCESS_KEY, CREDENTIALS_FILE_PATH, CREDENTIALS_FILE_TEXT);
			default -> throw new IllegalArgumentException("Unknown authentication-type: '" + authenticationType + "'");
		}

		// access-key pair must be complete

		var hasAccessKeyId = ValidationUtils.isNotBlank(configuration.getString(ACCESS_KEY_ID, "").trim());
		var hasSecretAccessKey = ValidationUtils.isNotBlank(configuration.getString(SECRET_ACCESS_KEY, "").trim());

		ValidationUtils.requireTrue(hasAccessKeyId == hasSecretAccessKey, "'" + ACCESS_KEY_ID + "' and '" + SECRET_ACCESS_KEY + "' must both be set or both be omitted");
	}

	// --- URL / ARN builders ---

	public static String buildSqsQueueUrl(String endpointUrl, String region, String accountId, String queue) {

		if (ValidationUtils.isNotBlank(endpointUrl)) {
			var base = endpointUrl.endsWith("/") ? endpointUrl : endpointUrl + "/";
			return base + accountId + "/" + queue;
		}

		var tld = region.startsWith("cn-") ? ".amazonaws.com.cn" : ".amazonaws.com";

		return "https://sqs." + region + tld + "/" + accountId + "/" + queue;
	}

	public static String buildSnsTopicArn(String region, String accountId, String topic) {
		return "arn:" + PartitionMetadata.of(Region.of(region)).id() + ":sns:" + region + ":" + accountId + ":" + topic;
	}

	// --- message attributes ---

	// the configured attributes and the custom headers are the same for every event; a custom header wins over an attribute with its name

	public static <T> Map<String, T> createStaticAttributes(MapConfiguration attributesConfiguration, Set<Map.Entry<String, String>> customHeaders, Function<String, T> createAttribute) {

		ValidationUtils.requireNonNull(attributesConfiguration, "attributesConfiguration is required");
		ValidationUtils.requireNonNull(customHeaders, "customHeaders is required");

		var attributes = new HashMap<String, T>();

		attributesConfiguration.getKeys().forEachRemaining(key -> {

			var value = attributesConfiguration.getString(key, "").trim();

			if (ValidationUtils.isNotBlank(value)) {
				attributes.put(key, createAttribute.apply(value));
			}
		});

		for (var entry : customHeaders) {
			attributes.put(entry.getKey(), createAttribute.apply(entry.getValue()));
		}

		return attributes;
	}

	// the attributes of the event always win

	public static <T> Map<String, T> createAttributes(EventMessage message, Map<String, T> staticAttributes, Function<String, T> createAttribute) {

		ValidationUtils.requireNonNull(message, "message is required");
		ValidationUtils.requireNonNull(staticAttributes, "staticAttributes is required");

		var attributes = new HashMap<>(staticAttributes);

		attributes.put(Constants.MESSAGE_HEADER_EVENT_KIND, createAttribute.apply(message.kind()));
		attributes.put(Constants.MESSAGE_HEADER_EVENT_TYPE, createAttribute.apply(message.eventType()));
		attributes.put(Constants.MESSAGE_HEADER_CONTENT_TYPE, createAttribute.apply(message.contentType()));

		return attributes;
	}

	// --- client builder ---

	public static <B extends AwsSyncClientBuilder<B, C> & AwsClientBuilder<B, C>, C> B configureClientBuilder(B clientBuilder, String region, AwsCredentialsProvider credentialsProvider, String endpointUrl, Duration timeout, TlsMaterial tls) {

		ValidationUtils.requireNonNull(clientBuilder, "clientBuilder is required");

		clientBuilder
			.region(Region.of(region))
			.credentialsProvider(credentialsProvider)
			.httpClient(createHttpClient(timeout, tls))
			.overrideConfiguration(configuration -> configuration.apiCallTimeout(timeout).apiCallAttemptTimeout(timeout));

		if (ValidationUtils.isNotBlank(endpointUrl)) {
			clientBuilder.endpointOverride(URI.create(endpointUrl));
		}

		return clientBuilder;
	}

	private static SdkHttpClient createHttpClient(Duration timeout, TlsMaterial tls) {

		ValidationUtils.requireNonNull(tls, "tls is required");

		var httpClientBuilder = UrlConnectionHttpClient.builder().socketTimeout(timeout).connectionTimeout(timeout);

		if (tls.isEnabled()) {

			httpClientBuilder.tlsTrustManagersProvider(() -> tls.getTrustManagerFactory().getTrustManagers());

			if (ValidationUtils.isNotNull(tls.getKeyManagerFactory())) {
				httpClientBuilder.tlsKeyManagersProvider(() -> tls.getKeyManagerFactory().getKeyManagers());
			}
		}

		return httpClientBuilder.build();
	}

	// --- credentials provider creation ---

	public static AwsCredentialsProvider createCredentialsProvider(String authenticationType, MapConfiguration config) {

		if (ValidationUtils.isBlank(authenticationType)) {
			return AnonymousCredentialsProvider.create();
		}

		return switch (authenticationType) {
			case "access-key" -> createStaticProvider(config);
			case "environment-variables" -> EnvironmentVariableCredentialsProvider.create();
			case "instance-metadata" -> InstanceProfileCredentialsProvider.create();
			case "container-credentials" -> createContainerProvider();
			case "credentials-file-path" -> createProfileProviderFromPath(config);
			case "credentials-file-text" -> createProfileProviderFromText(config);
			case "credentials-file-base64" -> createProfileProviderFromBase64(config);
			case "default-credentials-chain" -> DefaultCredentialsProvider.builder().build();
			case "web-identity-token" -> WebIdentityTokenFileCredentialsProvider.create();
			default -> throw new IllegalArgumentException("Unknown authentication-type: '" + authenticationType + "'. Valid values: access-key, environment-variables, instance-metadata, container-credentials, credentials-file-path, credentials-file-text, credentials-file-base64, default-credentials-chain, web-identity-token");
		};
	}

	private static AwsCredentialsProvider createStaticProvider(MapConfiguration config) {

		var accessKeyId = ValidationUtils.requireNonBlank(config.getString(ACCESS_KEY_ID, "").trim(), "'" + ACCESS_KEY_ID + "' is required when authentication-type is 'access-key'");
		var secretAccessKey = ValidationUtils.requireNonBlank(config.getString(SECRET_ACCESS_KEY, "").trim(), "'" + SECRET_ACCESS_KEY + "' is required when authentication-type is 'access-key'");

		return StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKeyId, secretAccessKey));
	}

	private static AwsCredentialsProvider createContainerProvider() {

		var relativeUri = System.getenv("AWS_CONTAINER_CREDENTIALS_RELATIVE_URI");
		var fullUri = System.getenv("AWS_CONTAINER_CREDENTIALS_FULL_URI");

		ValidationUtils.requireTrue(ValidationUtils.isNotBlank(relativeUri) || ValidationUtils.isNotBlank(fullUri), "authentication-type 'container-credentials' requires the AWS_CONTAINER_CREDENTIALS_RELATIVE_URI or AWS_CONTAINER_CREDENTIALS_FULL_URI environment variable (set automatically by the ECS/EKS agent)");

		return ContainerCredentialsProvider.create();
	}

	private static AwsCredentialsProvider createProfileProviderFromPath(MapConfiguration config) {

		var filePath = ValidationUtils.requireNonBlank(config.getString(CREDENTIALS_FILE_PATH, "").trim(), "'" + CREDENTIALS_FILE_PATH + "' is required when authentication-type is 'credentials-file-path'");
		var profile = resolveProfile(config);
		var profileFile = ProfileFile.builder().content(Path.of(filePath)).type(ProfileFile.Type.CREDENTIALS).build();

		var builder = ProfileCredentialsProvider.builder().profileFile(profileFile);

		if (ValidationUtils.isNotBlank(profile)) {
			builder.profileName(profile);
		}

		return builder.build();
	}

	private static AwsCredentialsProvider createProfileProviderFromText(MapConfiguration config) {

		var text = ValidationUtils.requireNonBlank(config.getString(CREDENTIALS_FILE_TEXT, "").trim(), "'" + CREDENTIALS_FILE_TEXT + "' is required when authentication-type is 'credentials-file-text'");

		return createProfileProviderFromContent(text.getBytes(StandardCharsets.UTF_8), config);
	}

	private static AwsCredentialsProvider createProfileProviderFromBase64(MapConfiguration config) {

		var base64 = ValidationUtils.requireNonBlank(config.getString(CREDENTIALS_FILE_BASE64, "").trim(), "'" + CREDENTIALS_FILE_BASE64 + "' is required when authentication-type is 'credentials-file-base64'");
		var decoded = Base64Utils.decode(base64);

		return createProfileProviderFromContent(decoded, config);
	}

	@SneakyThrows
	private static AwsCredentialsProvider createProfileProviderFromContent(byte[] content, MapConfiguration config) {

		var tempFile = Files.createTempFile("kete-aws-credentials-", ".ini");

		tempFile.toFile().deleteOnExit();

		Files.write(tempFile, content);

		var profile = resolveProfile(config);
		var profileFile = ProfileFile.builder().content(tempFile).type(ProfileFile.Type.CREDENTIALS).build();

		var builder = ProfileCredentialsProvider.builder().profileFile(profileFile);

		if (ValidationUtils.isNotBlank(profile)) {
			builder.profileName(profile);
		}

		return builder.build();
	}

	private static String resolveProfile(MapConfiguration config) {

		var profile = config.getString(CREDENTIALS_PROFILE, "").trim();

		if (ValidationUtils.isNotBlank(profile)) {
			return profile;
		}

		var envProfile = System.getenv("AWS_PROFILE");

		return ValidationUtils.isNotBlank(envProfile) ? envProfile : null;
	}
}
