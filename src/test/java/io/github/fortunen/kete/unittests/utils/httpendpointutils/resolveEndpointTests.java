package io.github.fortunen.kete.unittests.utils.httpendpointutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.utils.HttpEndpointUtils;

public class resolveEndpointTests {

	private final List<LogRecord> logRecords = new CopyOnWriteArrayList<>();
	private final Logger logger = Logger.getLogger(HttpEndpointUtils.class.getName());
	private final Handler logHandler = new Handler() {

		@Override
		public void publish(LogRecord logRecord) {
			logRecords.add(logRecord);
		}

		@Override
		public void flush() {}

		@Override
		public void close() {}
	};

	@BeforeEach
	public void setUp() {
		logger.addHandler(logHandler);
	}

	@AfterEach
	public void tearDown() {
		logger.removeHandler(logHandler);
	}

	private static MapConfiguration configuration(Map<String, Object> values) {
		return new MapConfiguration(new HashMap<>(values));
	}

	@Test
	public void shouldResolveHttpsUrlAndTurnTlsOn() {

		// act

		var endpoint = HttpEndpointUtils.resolveEndpoint(configuration(Map.of("url", "https://api.example/events?x=1")), TlsMaterial.builder().build());

		// assert

		assertThat(endpoint.scheme()).isEqualTo("https");
		assertThat(endpoint.host()).isEqualTo("api.example");
		assertThat(endpoint.port()).isEqualTo(443);
		assertThat(endpoint.pathAndQuery()).isEqualTo("/events?x=1");
		assertThat(endpoint.url()).isEqualTo("https://api.example:443/events?x=1");
		assertThat(endpoint.tlsFromUrl()).isTrue();
		assertThat(endpoint.tls().isEnabled()).isTrue();
		assertThat(endpoint.urlTemplated()).isFalse();
	}

	@Test
	public void shouldResolveHostPortAndPathWhenNoUrlIsGiven() {

		// act

		var endpoint = HttpEndpointUtils.resolveEndpoint(configuration(Map.of("host", "api.example", "port", 8080, "path-and-query", "events")), TlsMaterial.builder().build());

		// assert

		assertThat(endpoint.scheme()).isEqualTo("http");
		assertThat(endpoint.port()).isEqualTo(8080);
		assertThat(endpoint.pathAndQuery()).isEqualTo("/events");
		assertThat(endpoint.url()).isEqualTo("http://api.example:8080/events");
		assertThat(endpoint.parsedUri()).isNull();
	}

	@Test
	public void shouldKeepTemplatedUrlPlaceholders() {

		// act

		var endpoint = HttpEndpointUtils.resolveEndpoint(configuration(Map.of("url", "http://api.example/${realmLowerCase}/events")), TlsMaterial.builder().build());

		// assert

		assertThat(endpoint.url()).isEqualTo("http://api.example/${realmLowerCase}/events");
		assertThat(endpoint.urlTemplated()).isTrue();
	}

	@Test
	public void shouldRejectUnsupportedScheme() {

		// act

		var thrown = catchThrowable(() -> HttpEndpointUtils.resolveEndpoint(configuration(Map.of("url", "ftp://api.example/events")), TlsMaterial.builder().build()));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("url scheme must be 'http' or 'https'");
	}

	@Test
	public void shouldBuildBasicAuthenticationHeader() {

		// act

		var authentication = HttpEndpointUtils.resolveAuthentication(configuration(Map.of("basic-username", "alice", "basic-password", "secret")), "basic", null, null);

		// assert

		assertThat(authentication.headerName()).isEqualTo("Authorization");
		assertThat(authentication.headerValue()).isEqualTo("Basic YWxpY2U6c2VjcmV0");
		assertThat(authentication.oauth()).isNull();
		assertThat(authentication.oauthEnabled()).isFalse();
	}

	@Test
	public void shouldReturnNoAuthenticationWithoutAuthenticationType() {

		// act

		var authentication = HttpEndpointUtils.resolveAuthentication(configuration(Map.of()), null, null, null);

		// assert

		assertThat(authentication.headerName()).isNull();
		assertThat(authentication.headerValue()).isNull();
	}

	@Test
	public void shouldDropHeadersTheDestinationSetsItself() {

		// act

		var filtered = HttpEndpointUtils.filterCustomHeaders(Set.of(Map.entry("Content-Type", "text/plain"), Map.entry("X-EventType", "x"), Map.entry("X-Custom", "keep")));

		// assert

		assertThat(filtered).containsExactly(Map.entry("X-Custom", "keep"));
	}

	@Test
	public void shouldUseTheDefaultPortWhenTheUrlHasNoUsablePort() {

		// act

		var withoutPort = HttpEndpointUtils.resolveEndpoint(configuration(Map.of("url", "http://api.example/events")), TlsMaterial.builder().build());
		var withPortZero = HttpEndpointUtils.resolveEndpoint(configuration(Map.of("url", "http://api.example:0/events")), TlsMaterial.builder().build());

		// assert

		assertThat(withoutPort.port()).isEqualTo(80);
		assertThat(withPortZero.port()).isEqualTo(80);
	}

	@Test
	public void shouldNotWarnWhenOnlyTheUrlIsGiven() {

		// act

		HttpEndpointUtils.resolveEndpoint(configuration(Map.of("url", "http://api.example/events")), TlsMaterial.builder().build());

		// assert

		assertThat(logRecords).isEmpty();
	}

	@Test
	public void shouldWarnThatTheUrlOverridesTheHost() {

		// act

		HttpEndpointUtils.resolveEndpoint(configuration(Map.of("url", "http://api.example/events", "host", "other.example")), TlsMaterial.builder().build());

		// assert

		assertThat(logRecords).singleElement().satisfies(logRecord -> {
			assertThat(logRecord.getLevel()).isEqualTo(Level.WARNING);
			assertThat(logRecord.getMessage()).endsWith("The 'url' property takes precedence and overrides: host ");
		});
	}

	@Test
	public void shouldWarnThatTheUrlOverridesThePort() {

		// act

		HttpEndpointUtils.resolveEndpoint(configuration(Map.of("url", "http://api.example/events", "port", 8080)), TlsMaterial.builder().build());

		// assert

		assertThat(logRecords).singleElement().satisfies(logRecord -> {
			assertThat(logRecord.getLevel()).isEqualTo(Level.WARNING);
			assertThat(logRecord.getMessage()).endsWith("The 'url' property takes precedence and overrides: port ");
		});
	}

	@Test
	public void shouldWarnThatTheUrlOverridesThePath() {

		// act

		HttpEndpointUtils.resolveEndpoint(configuration(Map.of("url", "http://api.example/events", "path-and-query", "/other")), TlsMaterial.builder().build());

		// assert

		assertThat(logRecords).singleElement().satisfies(logRecord -> {
			assertThat(logRecord.getLevel()).isEqualTo(Level.WARNING);
			assertThat(logRecord.getMessage()).endsWith("The 'url' property takes precedence and overrides: path-and-query ");
		});
	}

	@Test
	public void shouldWarnThatTheUrlOverridesTheTlsSetting() {

		// act

		HttpEndpointUtils.resolveEndpoint(configuration(Map.of("url", "http://api.example/events", "tls.enabled", false)), TlsMaterial.builder().build());

		// assert

		assertThat(logRecords).singleElement().satisfies(logRecord -> {
			assertThat(logRecord.getLevel()).isEqualTo(Level.WARNING);
			assertThat(logRecord.getMessage()).endsWith("The 'url' property takes precedence and overrides: tls.enabled");
		});
	}
}
