package io.github.fortunen.kete.unittests.oauthmaterial;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.OAuthMaterial;

class usesClientTests {

	@Test
	void shouldRecognizeItsClient() {

		// arrange

		var oauth = OAuthMaterial.builder().withEnabled(true).withClientId("events-client").build();

		// act

		var uses = oauth.usesClient("events-client");

		// assert

		assertThat(uses).isTrue();
	}

	@Test
	void shouldNotConfuseClientsWithSimilarIds() {

		// arrange

		var oauth = OAuthMaterial.builder().withEnabled(true).withClientId("events-client").build();

		// act

		var usesOtherCase = oauth.usesClient("Events-Client");
		var usesPrefix = oauth.usesClient("events");
		var usesLonger = oauth.usesClient("events-client-2");
		var usesPadded = oauth.usesClient("events-client ");

		// assert

		assertThat(usesOtherCase).isFalse();
		assertThat(usesPrefix).isFalse();
		assertThat(usesLonger).isFalse();
		assertThat(usesPadded).isFalse();
	}

	@Test
	void shouldNotUseAnyClientWhenDisabled() {

		// arrange

		var oauth = OAuthMaterial.builder().withEnabled(false).withClientId("events-client").build();

		// act

		var uses = oauth.usesClient("events-client");

		// assert

		assertThat(uses).isFalse();
	}

	@Test
	void shouldNotFailOnAnEventWithoutClientId() {

		// arrange

		var oauth = OAuthMaterial.builder().withEnabled(true).withClientId("events-client").build();

		// act

		var uses = oauth.usesClient(null);

		// assert

		assertThat(uses).isFalse();
	}

	@Test
	void shouldNotFailWhenNoClientIsSet() {

		// arrange

		var oauth = OAuthMaterial.builder().withEnabled(true).build();

		// act

		var uses = oauth.usesClient("events-client");

		// assert

		assertThat(uses).isFalse();
	}
}
