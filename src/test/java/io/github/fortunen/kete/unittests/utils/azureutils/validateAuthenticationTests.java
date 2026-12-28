package io.github.fortunen.kete.unittests.utils.azureutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowable;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.AzureUtils;

class validateAuthenticationTests {

	@Test
	void shouldAcceptAValueWithoutAnAuthenticationType() {

		// act & assert

		assertThatCode(() -> AzureUtils.validateAuthentication(null, "connection-string", "Endpoint=sb://events")).doesNotThrowAnyException();
		assertThatCode(() -> AzureUtils.validateAuthentication("", "connection-string", "Endpoint=sb://events")).doesNotThrowAnyException();
		assertThatCode(() -> AzureUtils.validateAuthentication(" \t", "connection-string", "Endpoint=sb://events")).doesNotThrowAnyException();
	}

	@Test
	void shouldAcceptAValueForItsOwnAuthenticationType() {

		// act & assert

		assertThatCode(() -> AzureUtils.validateAuthentication("connection-string", "connection-string", "Endpoint=sb://events")).doesNotThrowAnyException();
		assertThatCode(() -> AzureUtils.validateAuthentication("access-key", "access-key", "secret")).doesNotThrowAnyException();
	}

	@Test
	void shouldAcceptAnotherAuthenticationTypeWithoutAValue() {

		// act & assert

		assertThatCode(() -> AzureUtils.validateAuthentication("managed-identity", "connection-string", null)).doesNotThrowAnyException();
		assertThatCode(() -> AzureUtils.validateAuthentication("managed-identity", "connection-string", "")).doesNotThrowAnyException();
		assertThatCode(() -> AzureUtils.validateAuthentication("managed-identity", "connection-string", " \n")).doesNotThrowAnyException();
	}

	@Test
	void shouldThrowWhenAConnectionStringIsNextToAnotherAuthenticationType() {

		// act

		var thrown = catchThrowable(() -> AzureUtils.validateAuthentication("managed-identity", "connection-string", "Endpoint=sb://events"));

		// assert

		assertThat(thrown)
			.isExactlyInstanceOf(IllegalStateException.class)
			.hasMessage("'connection-string' cannot be set when 'authentication-type' is 'managed-identity'");
	}

	@Test
	void shouldNotRevealAnAccessKeyThatIsNextToAnotherAuthenticationType() {

		// act

		var thrown = catchThrowable(() -> AzureUtils.validateAuthentication("default-azure-credential", "access-key", "top-secret"));

		// assert

		assertThat(thrown)
			.isExactlyInstanceOf(IllegalStateException.class)
			.hasMessage("'access-key' cannot be set when 'authentication-type' is 'default-azure-credential'");
	}
}
