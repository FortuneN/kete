package io.github.fortunen.kete.unittests.utils.pulsarutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import io.github.fortunen.kete.utils.JsonUtils;
import io.github.fortunen.kete.utils.PulsarUtils;
import org.junit.jupiter.api.Test;

public class createBasicAuthenticationParametersTests {

	@Test
	public void shouldWriteCredentialsAsJson() {

		// act

		var result = PulsarUtils.createBasicAuthenticationParameters("user", "pass");

		// assert

		assertThat(result).isEqualTo("{\"userId\":\"user\",\"password\":\"pass\"}");
	}

	@Test
	public void shouldEscapeCredentialsThatAreNotValidInsideJson() {

		// arrange

		var passwords = new String[] { "pa\"ss", "pa\\ss", "ends-with\\", "a\",\"b", "x\",\"userId\":\"other", "tab\tnew\nline" };

		for (var password : passwords) {

			// act

			var result = JsonUtils.parseJson(PulsarUtils.createBasicAuthenticationParameters("do\"main\\user", password));

			// assert

			assertThat(result.size()).isEqualTo(2);
			assertThat(result.get("userId").asText()).isEqualTo("do\"main\\user");
			assertThat(result.get("password").asText()).isEqualTo(password);
		}
	}

	@Test
	public void shouldKeepCredentialsThatWereEscapedByHand() {

		// act

		var result = JsonUtils.parseJson(PulsarUtils.createBasicAuthenticationParameters("domain\\\\user", "pa\\\"ss"));

		// assert

		assertThat(result.get("userId").asText()).isEqualTo("domain\\user");
		assertThat(result.get("password").asText()).isEqualTo("pa\"ss");
	}

	@Test
	public void shouldThrowWhenUsernameIsNull() {

		// act

		var thrown = catchThrowable(() -> PulsarUtils.createBasicAuthenticationParameters(null, "pass"));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("username is required");
	}

	@Test
	public void shouldThrowWhenPasswordIsNull() {

		// act

		var thrown = catchThrowable(() -> PulsarUtils.createBasicAuthenticationParameters("user", null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("password is required");
	}
}
