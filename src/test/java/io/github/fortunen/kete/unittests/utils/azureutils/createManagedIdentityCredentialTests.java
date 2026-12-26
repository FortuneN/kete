package io.github.fortunen.kete.unittests.utils.azureutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.HashMap;
import java.util.Map;

import com.azure.core.credential.TokenCredential;
import com.azure.identity.ManagedIdentityCredentialBuilder;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.AzureUtils;

class createManagedIdentityCredentialTests {

	@Test
	void shouldReturnTokenCredential() {

		// arrange

		var config = new MapConfiguration(new HashMap<>());

		// act

		var credential = AzureUtils.createManagedIdentityCredential(config);

		// assert

		assertThat(credential).isNotNull();
		assertThat(credential).isInstanceOf(TokenCredential.class);
	}

	@Test
	void shouldUseTheConfiguredClientId() {

		// arrange

		var config = new MapConfiguration(Map.of("managed-identity-client-id", "test-client-id-123"));

		try (var builders = mockConstruction(ManagedIdentityCredentialBuilder.class)) {

			// act

			AzureUtils.createManagedIdentityCredential(config);

			// assert

			verify(builders.constructed().getFirst()).clientId("test-client-id-123");
		}
	}

	@Test
	void shouldUseTheIdentityOfTheSystemWhenClientIdIsBlank() {

		// arrange

		var config = new MapConfiguration(Map.of("managed-identity-client-id", "   "));

		try (var builders = mockConstruction(ManagedIdentityCredentialBuilder.class)) {

			// act

			AzureUtils.createManagedIdentityCredential(config);

			// assert

			verify(builders.constructed().getFirst(), never()).clientId(any());
		}
	}

	@Test
	void shouldUseTheIdentityOfTheSystemWhenClientIdIsEmpty() {

		// arrange

		var config = new MapConfiguration(Map.of("managed-identity-client-id", ""));

		try (var builders = mockConstruction(ManagedIdentityCredentialBuilder.class)) {

			// act

			AzureUtils.createManagedIdentityCredential(config);

			// assert

			verify(builders.constructed().getFirst(), never()).clientId(any());
		}
	}

	@Test
	void shouldUseTheIdentityOfTheSystemWhenClientIdIsMissing() {

		// arrange

		var config = new MapConfiguration(Map.of("some-other-key", "value"));

		try (var builders = mockConstruction(ManagedIdentityCredentialBuilder.class)) {

			// act

			AzureUtils.createManagedIdentityCredential(config);

			// assert

			verify(builders.constructed().getFirst(), never()).clientId(any());
		}
	}

	@Test
	void shouldAskForTheUserAssignedIdentityOnlyWhenClientIdIsProvided() {

		// arrange

		var userAssigned = new MapConfiguration(Map.of("managed-identity-client-id", " test-client-id-123 "));
		var systemAssigned = new MapConfiguration(Map.of("managed-identity-client-id", "   "));

		try (var builders = mockConstruction(ManagedIdentityCredentialBuilder.class)) {

			// act

			AzureUtils.createManagedIdentityCredential(userAssigned);
			AzureUtils.createManagedIdentityCredential(systemAssigned);

			// assert

			verify(builders.constructed().get(0)).clientId("test-client-id-123");
			verify(builders.constructed().get(1), never()).clientId(any());
		}
	}
}
