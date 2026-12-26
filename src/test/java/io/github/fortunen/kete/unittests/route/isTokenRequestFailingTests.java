package io.github.fortunen.kete.unittests.route;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.github.fortunen.kete.DestinationConfig;
import io.github.fortunen.kete.OAuthMaterial;
import io.github.fortunen.kete.Route;
import org.junit.jupiter.api.Test;

class isTokenRequestFailingTests extends TestBase {

	@Test
	void shouldFollowTheTokenRequestsOfTheDestination() {

		// arrange

		var oauth = mock(OAuthMaterial.class);
		var destinationConfig = mock(DestinationConfig.class);
		when(destinationConfig.getOauth()).thenReturn(oauth);
		when(oauth.isTokenRequestFailing()).thenReturn(true, false);
		var route = new Route();
		route.setDestinationConfig(destinationConfig);

		// act

		var failingAtFirst = route.isTokenRequestFailing();
		var failingLater = route.isTokenRequestFailing();

		// assert

		assertThat(failingAtFirst).isTrue();
		assertThat(failingLater).isFalse();
	}

	@Test
	void shouldNotBeFailingWithoutOAuth() {

		// arrange

		var route = new Route();
		route.setDestinationConfig(mock(DestinationConfig.class));

		// act

		var failing = route.isTokenRequestFailing();

		// assert

		assertThat(failing).isFalse();
	}

	@Test
	void shouldNotBeFailingWithoutDestination() {

		// arrange

		var route = new Route();

		// act

		var failing = route.isTokenRequestFailing();

		// assert

		assertThat(failing).isFalse();
	}
}
