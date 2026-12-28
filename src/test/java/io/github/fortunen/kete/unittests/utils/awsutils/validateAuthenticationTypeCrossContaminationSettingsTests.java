package io.github.fortunen.kete.unittests.utils.awsutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.AwsUtils;

public class validateAuthenticationTypeCrossContaminationSettingsTests {

	private static final List<String> SETTINGS = List.of("access-key-id", "secret-access-key", "credentials-file-path", "credentials-file-text", "credentials-file-base64");

	// the settings that each authentication type reads

	private static final Map<String, List<String>> OWN_SETTINGS = Map.of(
		"access-key", List.of("access-key-id", "secret-access-key"),
		"environment-variables", List.of(),
		"instance-metadata", List.of(),
		"container-credentials", List.of(),
		"default-credentials-chain", List.of(),
		"web-identity-token", List.of(),
		"credentials-file-path", List.of("credentials-file-path"),
		"credentials-file-text", List.of("credentials-file-text"),
		"credentials-file-base64", List.of("credentials-file-base64"));

	private MapConfiguration configure(List<String> settings, String value) {

		var map = new HashMap<String, Object>();

		settings.forEach(setting -> map.put(setting, value));

		return new MapConfiguration(map);
	}

	@Test
	public void shouldAcceptTheSettingsThatAnAuthenticationTypeReads() {

		OWN_SETTINGS.forEach((authenticationType, settings) -> {

			// act

			var thrown = catchThrowable(() -> AwsUtils.validateAuthenticationTypeCrossContamination(authenticationType, configure(settings, "value")));

			// assert

			assertThat(thrown).as(authenticationType).isNull();
		});
	}

	@Test
	public void shouldRefuseEveryOtherSettingEvenNextToTheRightOnes() {

		OWN_SETTINGS.forEach((authenticationType, settings) -> SETTINGS.stream().filter(setting -> !settings.contains(setting)).forEach(setting -> {

			// arrange

			var configuration = configure(settings, "value");
			configuration.setProperty(setting, " value ");

			// act

			var thrown = catchThrowable(() -> AwsUtils.validateAuthenticationTypeCrossContamination(authenticationType, configuration));

			// assert

			assertThat(thrown)
				.as(authenticationType + " with " + setting)
				.isExactlyInstanceOf(IllegalStateException.class)
				.hasMessage("'" + setting + "' cannot be set when authentication-type is '" + authenticationType + "'");
		}));
	}

	@Test
	public void shouldIgnoreBlankSettingsForEveryAuthenticationType() {

		OWN_SETTINGS.keySet().forEach(authenticationType -> {

			// act

			var thrown = catchThrowable(() -> AwsUtils.validateAuthenticationTypeCrossContamination(authenticationType, configure(SETTINGS, " \t")));

			// assert

			assertThat(thrown).as(authenticationType).isNull();
		});
	}

	@Test
	public void shouldTreatABlankHalfOfTheAccessKeyAsMissing() {

		// arrange

		var withoutSecret = configure(SETTINGS, "  ");
		withoutSecret.setProperty("access-key-id", "AKIDEXAMPLE");

		var withoutId = configure(SETTINGS, "  ");
		withoutId.setProperty("secret-access-key", "secret");

		// act

		var thrownWithoutSecret = catchThrowable(() -> AwsUtils.validateAuthenticationTypeCrossContamination("access-key", withoutSecret));
		var thrownWithoutId = catchThrowable(() -> AwsUtils.validateAuthenticationTypeCrossContamination("access-key", withoutId));

		// assert

		assertThat(thrownWithoutSecret).isExactlyInstanceOf(IllegalStateException.class).hasMessage("'access-key-id' and 'secret-access-key' must both be set or both be omitted");
		assertThat(thrownWithoutId).isExactlyInstanceOf(IllegalStateException.class).hasMessage("'access-key-id' and 'secret-access-key' must both be set or both be omitted");
	}

	@Test
	public void shouldIgnoreSettingsThatAreNotAboutCredentials() {

		// arrange

		var configuration = configure(List.of("queue", "region", "credentials-profile", "account-id"), "value");

		// act & assert

		OWN_SETTINGS.keySet().forEach(authenticationType -> assertThatCode(() -> AwsUtils.validateAuthenticationTypeCrossContamination(authenticationType, configuration)).doesNotThrowAnyException());
	}

	@Test
	public void shouldThrowForAnotherSpellingOfAnAuthenticationType() {

		// act

		var thrown = catchThrowable(() -> AwsUtils.validateAuthenticationTypeCrossContamination("Access-Key", configure(SETTINGS, "value")));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalArgumentException.class).hasMessage("Unknown authentication-type: 'Access-Key'");
	}

	@Test
	public void shouldThrowWhenTheConfigurationIsNull() {

		OWN_SETTINGS.keySet().forEach(authenticationType -> {

			// act

			var thrown = catchThrowable(() -> AwsUtils.validateAuthenticationTypeCrossContamination(authenticationType, null));

			// assert

			assertThat(thrown).as(authenticationType).isExactlyInstanceOf(IllegalStateException.class).hasMessage("configuration is required");
		});
	}
}
