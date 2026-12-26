package io.github.fortunen.kete.unittests.route;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fortunen.kete.DestinationConfig;
import io.github.fortunen.kete.Route;
import io.github.fortunen.kete.destinations.http.HttpDestinationConfig;
import io.github.fortunen.kete.destinations.nats.NatsDestinationConfig;
import io.github.fortunen.kete.destinations.pulsar.PulsarDestinationConfig;
import io.github.fortunen.kete.destinations.signalr.SignalRDestinationConfig;
import io.github.fortunen.kete.destinations.soap.SoapDestinationConfig;
import io.github.fortunen.kete.destinations.socketio.SocketIODestinationConfig;
import io.github.fortunen.kete.destinations.websocket.WebSocketDestinationConfig;
import java.util.HashMap;
import java.util.Map;
import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.Test;

class usesOAuthClientTests extends TestBase {

	@Test
	void shouldKnowTheClientOfAnHttpDestination() {

		// arrange

		var route = createRoute(new HttpDestinationConfig(), Map.of("kind", "http", "url", "http://localhost/events", "authentication-type", "oauth"));

		// act

		var usesOwnClient = route.usesOAuthClient("events-client");
		var usesOtherClient = route.usesOAuthClient("shop");

		// assert

		assertThat(usesOwnClient).isTrue();
		assertThat(usesOtherClient).isFalse();
	}

	@Test
	void shouldKnowTheClientOfASoapDestination() {

		// arrange

		var route = createRoute(new SoapDestinationConfig(), Map.of("kind", "soap", "url", "http://localhost/events", "authentication-type", "oauth"));

		// act

		var usesOwnClient = route.usesOAuthClient("events-client");
		var usesOtherClient = route.usesOAuthClient("shop");

		// assert

		assertThat(usesOwnClient).isTrue();
		assertThat(usesOtherClient).isFalse();
	}

	@Test
	void shouldKnowTheClientOfAWebSocketDestination() {

		// arrange

		var route = createRoute(new WebSocketDestinationConfig(), Map.of("kind", "websocket", "url", "ws://localhost/events"));

		// act

		var usesOwnClient = route.usesOAuthClient("events-client");
		var usesOtherClient = route.usesOAuthClient("shop");

		// assert

		assertThat(usesOwnClient).isTrue();
		assertThat(usesOtherClient).isFalse();
	}

	@Test
	void shouldKnowTheClientOfASignalRDestination() {

		// arrange

		var route = createRoute(new SignalRDestinationConfig(), Map.of("kind", "signalr", "url", "http://localhost/hub", "method", "Send"));

		// act

		var usesOwnClient = route.usesOAuthClient("events-client");
		var usesOtherClient = route.usesOAuthClient("shop");

		// assert

		assertThat(usesOwnClient).isTrue();
		assertThat(usesOtherClient).isFalse();
	}

	@Test
	void shouldKnowTheClientOfASocketIODestination() {

		// arrange

		var route = createRoute(new SocketIODestinationConfig(), Map.of("kind", "socketio", "url", "http://localhost", "event-name", "events"));

		// act

		var usesOwnClient = route.usesOAuthClient("events-client");
		var usesOtherClient = route.usesOAuthClient("shop");

		// assert

		assertThat(usesOwnClient).isTrue();
		assertThat(usesOtherClient).isFalse();
	}

	@Test
	void shouldKnowTheClientOfAPulsarDestination() {

		// arrange

		var route = createRoute(new PulsarDestinationConfig(), Map.of("kind", "pulsar", "service-url", "pulsar://localhost:6650", "topic", "events", "authentication-type", "oauth"));

		// act

		var usesOwnClient = route.usesOAuthClient("events-client");
		var usesOtherClient = route.usesOAuthClient("shop");

		// assert

		assertThat(usesOwnClient).isTrue();
		assertThat(usesOtherClient).isFalse();
	}

	@Test
	void shouldNotUseAnyClientWhenTheDestinationHasNoOAuth() {

		// arrange

		var route = createRoute(new NatsDestinationConfig(), Map.of("kind", "nats", "servers", "nats://localhost:4222", "subject", "events", "authentication-method", "none"));

		// act

		var uses = route.usesOAuthClient("events-client");

		// assert

		assertThat(uses).isFalse();
	}

	@Test
	void shouldNotUseAnyClientWhenHttpAuthenticationIsNotOAuth() {

		// arrange

		var route = createRoute(new HttpDestinationConfig(), Map.of("kind", "http", "url", "http://localhost/events"));

		// act

		var uses = route.usesOAuthClient("events-client");

		// assert

		assertThat(uses).isFalse();
	}

	@Test
	void shouldNotUseAnyClientWithoutDestination() {

		// arrange

		var route = new Route();

		// act

		var uses = route.usesOAuthClient("events-client");

		// assert

		assertThat(uses).isFalse();
	}

	private static Route createRoute(DestinationConfig destinationConfig, Map<String, String> properties) {

		var map = new HashMap<String, Object>(properties);
		map.put("oauth.enabled", "true");
		map.put("oauth.token-url", "http://localhost/token");
		map.put("oauth.client-id", "events-client");
		map.put("oauth.client-secret", "test-secret");

		destinationConfig.setConfiguration(new MapConfiguration(map));
		destinationConfig.initialize();

		var route = new Route();
		route.setDestinationConfig(destinationConfig);

		return route;
	}
}
