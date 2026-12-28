package io.github.fortunen.kete.unittests.utils.azureutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.AzureUtils;

class getConnectionStringValueTests {

	private static final String CONNECTION_STRING = "Endpoint=sb://events.servicebus.windows.net/;SharedAccessKeyName=RootManageSharedAccessKey;SharedAccessKey=c2VjcmV0+/a=;EntityPath=keycloak";

	@Test
	void shouldReturnTheFirstMiddleAndLastValue() {

		// act & assert

		assertThat(AzureUtils.getConnectionStringValue(CONNECTION_STRING, "Endpoint")).contains("sb://events.servicebus.windows.net/");
		assertThat(AzureUtils.getConnectionStringValue(CONNECTION_STRING, "SharedAccessKeyName")).contains("RootManageSharedAccessKey");
		assertThat(AzureUtils.getConnectionStringValue(CONNECTION_STRING, "EntityPath")).contains("keycloak");
	}

	@Test
	void shouldKeepTheEqualsSignsOfAValue() {

		// act - SharedAccessKeyName comes first and starts with the same text

		var result = AzureUtils.getConnectionStringValue(CONNECTION_STRING, "SharedAccessKey");

		// assert

		assertThat(result).contains("c2VjcmV0+/a=");
	}

	@Test
	void shouldNotFindANameInsideAnotherNameOrValue() {

		// act & assert

		assertThat(AzureUtils.getConnectionStringValue(CONNECTION_STRING, "AccessKey")).isEmpty();
		assertThat(AzureUtils.getConnectionStringValue(CONNECTION_STRING, "Shared")).isEmpty();
		assertThat(AzureUtils.getConnectionStringValue("Description=Endpoint=http://other", "Endpoint")).isEmpty();
	}

	@Test
	void shouldTakeTheNameLiterally() {

		// act & assert

		assertThat(AzureUtils.getConnectionStringValue(CONNECTION_STRING, ".*")).isEmpty();
	}

	@Test
	void shouldReturnTheFirstOfSeveralValues() {

		// act

		var result = AzureUtils.getConnectionStringValue("Endpoint=http://first;Endpoint=http://second", "Endpoint");

		// assert

		assertThat(result).contains("http://first");
	}

	@Test
	void shouldReturnAnEmptyValue() {

		// act

		var result = AzureUtils.getConnectionStringValue("EntityPath=;Endpoint=http://events", "EntityPath");

		// assert

		assertThat(result).contains("");
	}

	@Test
	void shouldNotChangeHostileText() {

		// act

		var result = AzureUtils.getConnectionStringValue("SharedAccessKey= \"a\" 'b'\r\n\u20AC ${realm} ;Endpoint=http://events", "SharedAccessKey");

		// assert

		assertThat(result).contains(" \"a\" 'b'\r\n\u20AC ${realm} ");
	}

	@Test
	void shouldFindNothingInTextThatIsNoConnectionString() {

		for (var connectionString : new String[] { "", " ", ";", ";;;", "=", "Endpoint", "http://events" }) {

			// act

			var result = AzureUtils.getConnectionStringValue(connectionString, "Endpoint");

			// assert

			assertThat(result).as(connectionString).isEmpty();
		}
	}

	@Test
	void shouldThrowWhenTheConnectionStringIsNull() {

		// act

		var thrown = catchThrowable(() -> AzureUtils.getConnectionStringValue(null, "Endpoint"));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("connectionString is required");
	}
}
