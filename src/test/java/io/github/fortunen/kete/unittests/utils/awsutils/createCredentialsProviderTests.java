package io.github.fortunen.kete.unittests.utils.awsutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mockStatic;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.testutils.DeleteOnExitUtils;
import io.github.fortunen.kete.utils.AwsUtils;
import io.github.fortunen.kete.utils.Base64Utils;
import software.amazon.awssdk.auth.credentials.AnonymousCredentialsProvider;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.ContainerCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.EnvironmentVariableCredentialsProvider;
import software.amazon.awssdk.auth.credentials.InstanceProfileCredentialsProvider;
import software.amazon.awssdk.auth.credentials.ProfileCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.auth.credentials.WebIdentityTokenFileCredentialsProvider;
import uk.org.webcompere.systemstubs.environment.EnvironmentVariables;
import uk.org.webcompere.systemstubs.properties.SystemProperties;

public class createCredentialsProviderTests {

	private static final String CREDENTIALS_CONTENT = "[default]\naws_access_key_id=AKIAIOSFODNN7EXAMPLE\naws_secret_access_key=wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY\n";

	// =========================================================================
	// Blank / null authentication-type → Anonymous
	// =========================================================================

	@Test
	public void shouldReturnAnonymousProviderWhenAuthenticationTypeIsBlank() {

		// arrange

		var map = new HashMap<String, Object>();
		var config = new MapConfiguration(map);

		// act

		var result = AwsUtils.createCredentialsProvider("", config);

		// assert

		assertThat(result).isInstanceOf(AnonymousCredentialsProvider.class);
	}

	@Test
	public void shouldReturnAnonymousProviderWhenAuthenticationTypeIsNull() {

		// arrange

		var map = new HashMap<String, Object>();
		var config = new MapConfiguration(map);

		// act

		var result = AwsUtils.createCredentialsProvider(null, config);

		// assert

		assertThat(result).isInstanceOf(AnonymousCredentialsProvider.class);
	}

	// =========================================================================
	// access-key
	// =========================================================================

	@Test
	public void shouldReturnStaticProviderForAccessKey() {

		// arrange

		var map = new HashMap<String, Object>();
		map.put("access-key-id", "AKIAIOSFODNN7EXAMPLE");
		map.put("secret-access-key", "wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY");
		var config = new MapConfiguration(map);

		// act

		var result = AwsUtils.createCredentialsProvider("access-key", config);

		// assert

		assertThat(result).isInstanceOf(StaticCredentialsProvider.class);

		var credentials = (AwsBasicCredentials) result.resolveCredentials();
		assertThat(credentials.accessKeyId()).isEqualTo("AKIAIOSFODNN7EXAMPLE");
		assertThat(credentials.secretAccessKey()).isEqualTo("wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY");
	}

	@Test
	public void shouldThrowWhenAccessKeyIdMissing() {

		// arrange

		var map = new HashMap<String, Object>();
		map.put("secret-access-key", "wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY");
		var config = new MapConfiguration(map);

		// act

		var thrown = catchThrowable(() -> AwsUtils.createCredentialsProvider("access-key", config));

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("'access-key-id' is required when authentication-type is 'access-key'");
	}

	@Test
	public void shouldThrowWhenSecretAccessKeyMissing() {

		// arrange

		var map = new HashMap<String, Object>();
		map.put("access-key-id", "AKIAIOSFODNN7EXAMPLE");
		var config = new MapConfiguration(map);

		// act

		var thrown = catchThrowable(() -> AwsUtils.createCredentialsProvider("access-key", config));

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("'secret-access-key' is required when authentication-type is 'access-key'");
	}

	// =========================================================================
	// environment-variables
	// =========================================================================

	@Test
	public void shouldReturnEnvironmentVariableProvider() {

		// arrange

		var map = new HashMap<String, Object>();
		var config = new MapConfiguration(map);

		// act

		var result = AwsUtils.createCredentialsProvider("environment-variables", config);

		// assert

		assertThat(result).isInstanceOf(EnvironmentVariableCredentialsProvider.class);
	}

	// =========================================================================
	// instance-metadata
	// =========================================================================

	@Test
	public void shouldReturnInstanceProfileProvider() {

		// arrange

		var map = new HashMap<String, Object>();
		var config = new MapConfiguration(map);

		// act

		var result = AwsUtils.createCredentialsProvider("instance-metadata", config);

		// assert

		assertThat(result).isInstanceOf(InstanceProfileCredentialsProvider.class);
	}

	// =========================================================================
	// credentials-file-path
	// =========================================================================

	@Test
	public void shouldReturnProfileProviderFromPath() throws IOException {

		// arrange

		var tempFile = Files.createTempFile("kete-test-creds-", ".ini");
		tempFile.toFile().deleteOnExit();
		Files.writeString(tempFile, CREDENTIALS_CONTENT);

		var map = new HashMap<String, Object>();
		map.put("credentials-file-path", tempFile.toString());
		var config = new MapConfiguration(map);

		// act

		var result = AwsUtils.createCredentialsProvider("credentials-file-path", config);

		// assert

		assertThat(result).isInstanceOf(ProfileCredentialsProvider.class);

		var credentials = (AwsBasicCredentials) result.resolveCredentials();
		assertThat(credentials.accessKeyId()).isEqualTo("AKIAIOSFODNN7EXAMPLE");
		assertThat(credentials.secretAccessKey()).isEqualTo("wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY");
	}

	@Test
	public void shouldReturnProfileProviderFromPathWithCustomProfile() throws IOException {

		// arrange

		var content = "[custom]\naws_access_key_id=CUSTOMKEY\naws_secret_access_key=CUSTOMSECRET\n";
		var tempFile = Files.createTempFile("kete-test-creds-", ".ini");
		tempFile.toFile().deleteOnExit();
		Files.writeString(tempFile, content);

		var map = new HashMap<String, Object>();
		map.put("credentials-file-path", tempFile.toString());
		map.put("credentials-profile", "custom");
		var config = new MapConfiguration(map);

		// act

		var result = AwsUtils.createCredentialsProvider("credentials-file-path", config);

		// assert

		assertThat(result).isInstanceOf(ProfileCredentialsProvider.class);

		var credentials = (AwsBasicCredentials) result.resolveCredentials();
		assertThat(credentials.accessKeyId()).isEqualTo("CUSTOMKEY");
		assertThat(credentials.secretAccessKey()).isEqualTo("CUSTOMSECRET");
	}

	@Test
	public void shouldThrowWhenCredentialsFilePathMissing() {

		// arrange

		var map = new HashMap<String, Object>();
		var config = new MapConfiguration(map);

		// act

		var thrown = catchThrowable(() -> AwsUtils.createCredentialsProvider("credentials-file-path", config));

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("'credentials-file-path' is required when authentication-type is 'credentials-file-path'");
	}

	// =========================================================================
	// credentials-file-text
	// =========================================================================

	@Test
	public void shouldReturnProfileProviderFromText() {

		// arrange

		var map = new HashMap<String, Object>();
		map.put("credentials-file-text", CREDENTIALS_CONTENT);
		var config = new MapConfiguration(map);

		// act

		var result = AwsUtils.createCredentialsProvider("credentials-file-text", config);

		// assert

		assertThat(result).isInstanceOf(ProfileCredentialsProvider.class);

		var credentials = (AwsBasicCredentials) result.resolveCredentials();
		assertThat(credentials.accessKeyId()).isEqualTo("AKIAIOSFODNN7EXAMPLE");
		assertThat(credentials.secretAccessKey()).isEqualTo("wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY");
	}

	@Test
	public void shouldThrowWhenCredentialsFileTextMissing() {

		// arrange

		var map = new HashMap<String, Object>();
		var config = new MapConfiguration(map);

		// act

		var thrown = catchThrowable(() -> AwsUtils.createCredentialsProvider("credentials-file-text", config));

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("'credentials-file-text' is required when authentication-type is 'credentials-file-text'");
	}

	// =========================================================================
	// credentials-file-base64
	// =========================================================================

	@Test
	public void shouldReturnProfileProviderFromBase64() {

		// arrange

		var base64 = Base64Utils.encode(CREDENTIALS_CONTENT.getBytes(StandardCharsets.UTF_8));

		var map = new HashMap<String, Object>();
		map.put("credentials-file-base64", base64);
		var config = new MapConfiguration(map);

		// act

		var result = AwsUtils.createCredentialsProvider("credentials-file-base64", config);

		// assert

		assertThat(result).isInstanceOf(ProfileCredentialsProvider.class);

		var credentials = (AwsBasicCredentials) result.resolveCredentials();
		assertThat(credentials.accessKeyId()).isEqualTo("AKIAIOSFODNN7EXAMPLE");
		assertThat(credentials.secretAccessKey()).isEqualTo("wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY");
	}

	@Test
	public void shouldThrowWhenCredentialsFileBase64Missing() {

		// arrange

		var map = new HashMap<String, Object>();
		var config = new MapConfiguration(map);

		// act

		var thrown = catchThrowable(() -> AwsUtils.createCredentialsProvider("credentials-file-base64", config));

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("'credentials-file-base64' is required when authentication-type is 'credentials-file-base64'");
	}

	// =========================================================================
	// container-credentials
	// =========================================================================

	@Test
	public void shouldThrowWhenContainerCredentialsEnvVarsMissing() {

		// arrange

		var map = new HashMap<String, Object>();
		var config = new MapConfiguration(map);

		// act

		var thrown = catchThrowable(() -> AwsUtils.createCredentialsProvider("container-credentials", config));

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("authentication-type 'container-credentials' requires the AWS_CONTAINER_CREDENTIALS_RELATIVE_URI or AWS_CONTAINER_CREDENTIALS_FULL_URI environment variable (set automatically by the ECS/EKS agent)");
	}

	@Test
	public void shouldReturnContainerProviderWhenRelativeUriIsSet() throws Exception {

		// arrange

		var config = new MapConfiguration(new HashMap<>());
		var environment = new EnvironmentVariables("AWS_CONTAINER_CREDENTIALS_RELATIVE_URI", "/v2/credentials");

		// act

		var result = environment.execute(() -> AwsUtils.createCredentialsProvider("container-credentials", config));

		// assert

		assertThat(result).isInstanceOf(ContainerCredentialsProvider.class);
	}

	@Test
	public void shouldReturnContainerProviderWhenFullUriIsSet() throws Exception {

		// arrange

		var config = new MapConfiguration(new HashMap<>());
		var environment = new EnvironmentVariables("AWS_CONTAINER_CREDENTIALS_FULL_URI", "http://localhost/credentials");

		// act

		var result = environment.execute(() -> AwsUtils.createCredentialsProvider("container-credentials", config));

		// assert

		assertThat(result).isInstanceOf(ContainerCredentialsProvider.class);
	}

	// =========================================================================
	// default-credentials-chain
	// =========================================================================

	@Test
	public void shouldReturnDefaultCredentialsProvider() {

		// arrange

		var map = new HashMap<String, Object>();
		var config = new MapConfiguration(map);

		// act

		var result = AwsUtils.createCredentialsProvider("default-credentials-chain", config);

		// assert

		assertThat(result).isInstanceOf(DefaultCredentialsProvider.class);
	}

	// =========================================================================
	// web-identity-token
	// =========================================================================

	@Test
	public void shouldReturnWebIdentityTokenProvider() {

		// arrange

		var config = new MapConfiguration(new HashMap<>());

		// act

		var result = AwsUtils.createCredentialsProvider("web-identity-token", config);

		// assert

		assertThat(result).isInstanceOf(WebIdentityTokenFileCredentialsProvider.class);
	}

	@Test
	public void shouldNameTheMissingVariableWhenThereIsNoWebIdentityToken() {

		// arrange

		var provider = AwsUtils.createCredentialsProvider("web-identity-token", new MapConfiguration(new HashMap<>()));

		// act

		var thrown = catchThrowable(() -> provider.resolveCredentials());

		// assert

		assertThat(thrown).hasMessageContaining("AWS_WEB_IDENTITY_TOKEN_FILE");
	}

	// =========================================================================
	// Unknown authentication-type
	// =========================================================================

	@Test
	public void shouldThrowForUnknownAuthenticationType() {

		// arrange

		var map = new HashMap<String, Object>();
		var config = new MapConfiguration(map);

		// act

		var thrown = catchThrowable(() -> AwsUtils.createCredentialsProvider("oauth2", config));

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessage("Unknown authentication-type: 'oauth2'. Valid values: access-key, environment-variables, instance-metadata, container-credentials, credentials-file-path, credentials-file-text, credentials-file-base64, default-credentials-chain, web-identity-token");
	}

	@Test
	public void shouldReturnProfileProviderFromTextWithCustomProfile() {

		// arrange

		var map = new HashMap<String, Object>();
		map.put("credentials-file-text", CREDENTIALS_CONTENT + "[custom]\naws_access_key_id=CUSTOMKEY\naws_secret_access_key=CUSTOMSECRET\n");
		map.put("credentials-profile", "custom");
		var config = new MapConfiguration(map);

		// act

		var result = AwsUtils.createCredentialsProvider("credentials-file-text", config);

		// assert

		var credentials = (AwsBasicCredentials) result.resolveCredentials();
		assertThat(credentials.accessKeyId()).isEqualTo("CUSTOMKEY");
		assertThat(credentials.secretAccessKey()).isEqualTo("CUSTOMSECRET");
	}

	@Test
	public void shouldUseProfileFromEnvironment() throws Exception {

		// arrange

		var map = new HashMap<String, Object>();
		map.put("credentials-file-text", CREDENTIALS_CONTENT + "[team]\naws_access_key_id=TEAMKEY\naws_secret_access_key=TEAMSECRET\n[custom]\naws_access_key_id=CUSTOMKEY\naws_secret_access_key=CUSTOMSECRET\n");
		var config = new MapConfiguration(map);
		var environment = new EnvironmentVariables("AWS_PROFILE", "team");

		// act

		var credentials = environment.execute(() -> AwsUtils.createCredentialsProvider("credentials-file-text", config).resolveCredentials());

		// assert

		assertThat(credentials.accessKeyId()).isEqualTo("TEAMKEY");
	}

	@Test
	public void shouldPreferProfileFromEnvironmentOverTheOneOfTheSystemProperty() throws Exception {

		// arrange

		var map = new HashMap<String, Object>();
		map.put("credentials-file-text", CREDENTIALS_CONTENT + "[team]\naws_access_key_id=TEAMKEY\naws_secret_access_key=TEAMSECRET\n[custom]\naws_access_key_id=CUSTOMKEY\naws_secret_access_key=CUSTOMSECRET\n");
		var config = new MapConfiguration(map);
		var environment = new EnvironmentVariables("AWS_PROFILE", "team");
		var systemProperties = new SystemProperties("aws.profile", "custom");

		// act

		var credentials = environment.execute(() -> systemProperties.execute(() -> AwsUtils.createCredentialsProvider("credentials-file-text", config).resolveCredentials()));

		// assert

		assertThat(credentials.accessKeyId()).isEqualTo("TEAMKEY");
	}

	@Test
	public void shouldPreferConfigProfileOverEnvironment() throws Exception {

		// arrange

		var map = new HashMap<String, Object>();
		map.put("credentials-file-text", CREDENTIALS_CONTENT + "[team]\naws_access_key_id=TEAMKEY\naws_secret_access_key=TEAMSECRET\n[custom]\naws_access_key_id=CUSTOMKEY\naws_secret_access_key=CUSTOMSECRET\n");
		map.put("credentials-profile", "custom");
		var config = new MapConfiguration(map);
		var environment = new EnvironmentVariables("AWS_PROFILE", "team");

		// act

		var credentials = environment.execute(() -> AwsUtils.createCredentialsProvider("credentials-file-text", config).resolveCredentials());

		// assert

		assertThat(credentials.accessKeyId()).isEqualTo("CUSTOMKEY");
	}

	@Test
	public void shouldDeleteTemporaryCredentialsFileOnExit() throws IOException {

		// arrange

		var map = new HashMap<String, Object>();
		map.put("credentials-file-text", CREDENTIALS_CONTENT);
		var config = new MapConfiguration(map);
		var createdFiles = new ArrayList<Path>();

		// act

		try (var files = mockStatic(Files.class, CALLS_REAL_METHODS)) {

			files.when(() -> Files.createTempFile(anyString(), anyString())).thenAnswer(invocation -> {
				var file = (Path) invocation.callRealMethod();
				createdFiles.add(file);
				return file;
			});

			AwsUtils.createCredentialsProvider("credentials-file-text", config);
		}

		// assert

		assertThat(createdFiles).singleElement().satisfies(file -> assertThat(DeleteOnExitUtils.isDeletedOnExit(file)).isTrue());
	}
}
