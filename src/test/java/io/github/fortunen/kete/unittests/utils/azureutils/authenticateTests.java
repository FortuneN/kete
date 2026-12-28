package io.github.fortunen.kete.unittests.utils.azureutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.Test;

import com.azure.core.credential.TokenCredential;
import com.azure.identity.DefaultAzureCredential;
import com.azure.identity.ManagedIdentityCredential;

import io.github.fortunen.kete.utils.AzureUtils;

class authenticateTests {

	private static final String CONNECTION_STRING = "Endpoint=sb://events.servicebus.windows.net/;SharedAccessKey=a2V5==";

	private final List<String> primaryValues = new ArrayList<>();
	private final List<TokenCredential> tokenCredentials = new ArrayList<>();

	private void authenticate(String authenticationType, String primaryAuthenticationType, String primaryValue) {
		AzureUtils.authenticate(authenticationType, new MapConfiguration(new HashMap<>()), primaryAuthenticationType, primaryValue, primaryValues::add, tokenCredentials::add);
	}

	@Test
	void shouldUseTheValueWhenNoAuthenticationTypeIsSet() {

		for (var authenticationType : new String[] { null, "", " \t" }) {

			// arrange

			primaryValues.clear();

			// act

			authenticate(authenticationType, "connection-string", CONNECTION_STRING);

			// assert

			assertThat(primaryValues).containsExactly(CONNECTION_STRING);
			assertThat(tokenCredentials).isEmpty();
		}
	}

	@Test
	void shouldUseTheValueForItsOwnAuthenticationType() {

		// act

		authenticate("access-key", "access-key", "secret");

		// assert

		assertThat(primaryValues).containsExactly("secret");
		assertThat(tokenCredentials).isEmpty();
	}

	@Test
	void shouldUseAManagedIdentity() {

		// arrange

		var configuration = new MapConfiguration(new HashMap<>(Map.of("managed-identity-client-id", " 11111111-2222-3333-4444-555555555555 ")));

		// act

		AzureUtils.authenticate("managed-identity", configuration, "connection-string", "", primaryValues::add, tokenCredentials::add);

		// assert

		assertThat(primaryValues).isEmpty();
		assertThat(tokenCredentials).hasSize(1);
		assertThat(tokenCredentials.getFirst()).isInstanceOfSatisfying(ManagedIdentityCredential.class, credential -> assertThat(credential.getClientId()).isEqualTo("11111111-2222-3333-4444-555555555555"));
	}

	@Test
	void shouldUseTheDefaultCredentialOfAzure() {

		// act

		authenticate("default-azure-credential", "connection-string", "");

		// assert

		assertThat(primaryValues).isEmpty();
		assertThat(tokenCredentials).hasSize(1);
		assertThat(tokenCredentials.getFirst()).isInstanceOf(DefaultAzureCredential.class);
	}

	@Test
	void shouldThrowWhenNeitherAValueNorAnAuthenticationTypeIsSet() {

		for (var primaryValue : new String[] { null, "", " \t" }) {

			// act

			var thrown = catchThrowable(() -> authenticate("", "access-key", primaryValue));

			// assert

			assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("'access-key' or 'authentication-type' must be set");
			assertThat(primaryValues).isEmpty();
			assertThat(tokenCredentials).isEmpty();
		}
	}

	@Test
	void shouldThrowWhenTheValueOfItsOwnAuthenticationTypeIsMissing() {

		for (var primaryValue : new String[] { null, "", " \t" }) {

			// act

			var thrown = catchThrowable(() -> authenticate("connection-string", "connection-string", primaryValue));

			// assert

			assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("connection-string is required when authentication-type is 'connection-string'");
			assertThat(primaryValues).isEmpty();
			assertThat(tokenCredentials).isEmpty();
		}
	}

	@Test
	void shouldThrowForAnUnknownAuthenticationType() {

		// act

		var thrown = catchThrowable(() -> authenticate("Managed-Identity", "connection-string", CONNECTION_STRING));

		// assert

		assertThat(thrown)
			.isExactlyInstanceOf(IllegalStateException.class)
			.hasMessage("unsupported authentication-type: 'Managed-Identity' — valid options: connection-string, managed-identity, default-azure-credential");
		assertThat(primaryValues).isEmpty();
		assertThat(tokenCredentials).isEmpty();
	}

	@Test
	void shouldThrowWhenNothingTakesTheValue() {

		// act

		var thrown = catchThrowable(() -> AzureUtils.authenticate("managed-identity", new MapConfiguration(new HashMap<>()), "connection-string", "", null, tokenCredentials::add));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("onPrimaryValue is required");
		assertThat(tokenCredentials).isEmpty();
	}

	@Test
	void shouldPassOnTheExceptionOfTheOneThatTakesTheValue() {

		// arrange

		var failure = new IllegalArgumentException("connection string refused");

		// act

		var thrown = catchThrowable(() -> AzureUtils.authenticate("connection-string", new MapConfiguration(new HashMap<>()), "connection-string", CONNECTION_STRING, value -> {
			throw failure;
		}, tokenCredentials::add));

		// assert

		assertThat(thrown).isSameAs(failure);
	}

	@Test
	void shouldPassOnTheExceptionOfTheOneThatTakesTheCredential() {

		// arrange

		var failure = new IllegalStateException("endpoint is required");

		// act

		var thrown = catchThrowable(() -> AzureUtils.authenticate("managed-identity", new MapConfiguration(new HashMap<>()), "connection-string", "", primaryValues::add, credential -> {
			throw failure;
		}));

		// assert

		assertThat(thrown).isSameAs(failure);
	}
}
