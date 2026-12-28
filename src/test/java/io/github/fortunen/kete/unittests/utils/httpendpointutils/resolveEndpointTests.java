package io.github.fortunen.kete.unittests.utils.httpendpointutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;

import java.net.URI;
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
import io.github.fortunen.kete.utils.HeaderUtils;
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

		var filtered = HttpEndpointUtils.filterCustomHeaders(Set.of(Map.entry("Content-Type", "text/plain"), Map.entry("X-EventType", "x"), Map.entry("X-Custom", "keep")), new HttpEndpointUtils.Authentication(null, null, null, false));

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

	private static TlsMaterial tls(boolean enabled) {
		return TlsMaterial.builder().withEnabled(enabled).build();
	}

	private static Throwable resolveAndFail(Map<String, Object> values) {
		return catchThrowable(() -> HttpEndpointUtils.resolveEndpoint(configuration(values), tls(false)));
	}

	@Test
	public void shouldTakeEverythingFromTheUrl() {

		// arrange

		var tls = tls(false);

		// act

		var endpoint = HttpEndpointUtils.resolveEndpoint(configuration(Map.of("url", " http://api.example:8080/a%20b/events?x=%26&y=2 ")), tls);

		// assert

		assertThat(endpoint).isEqualTo(new HttpEndpointUtils.Endpoint(
			"http://api.example:8080/a%20b/events?x=%26&y=2",
			"http://api.example:8080/a%20b/events?x=%26&y=2",
			URI.create("http://api.example:8080/a%20b/events?x=%26&y=2"),
			"http", "api.example", 8080, "/a%20b/events", "x=%26&y=2", "/a%20b/events?x=%26&y=2",
			false, false, false, false, false, null, tls, false));
		assertThat(endpoint.tls()).isSameAs(tls);
	}

	@Test
	public void shouldTakeEverythingFromTheSettingsWithoutUrl() {

		// arrange

		var tls = tls(false);

		// act

		var endpoint = HttpEndpointUtils.resolveEndpoint(configuration(Map.of("url", " ", "host", " api.example ", "port", 8080, "path-and-query", " /events?x=1 ")), tls);

		// assert

		assertThat(endpoint).isEqualTo(new HttpEndpointUtils.Endpoint(
			"http://api.example:8080/events?x=1", "", null, "http", "api.example", 8080, null, null, "/events?x=1",
			false, false, false, false, false, null, tls, false));
		assertThat(endpoint.tls()).isSameAs(tls);
	}

	@Test
	public void shouldTellWhichSettingsTheUrlOverrides() {

		// arrange

		var values = Map.<String, Object>of("url", "http://api.example/events", "host", "other.example", "port", 8443, "path-and-query", "/other", "tls.enabled", false);

		// act

		var endpoint = HttpEndpointUtils.resolveEndpoint(configuration(values), tls(false));

		// assert

		assertThat(endpoint.hasHost()).isTrue();
		assertThat(endpoint.hasPort()).isTrue();
		assertThat(endpoint.hasPath()).isTrue();
		assertThat(endpoint.hasTlsEnabled()).isTrue();
		assertThat(endpoint.url()).isEqualTo("http://api.example:80/events");
		assertThat(logRecords).singleElement().satisfies(logRecord -> assertThat(logRecord.getMessage()).isEqualTo("Both 'url' and individual properties (host/port/path-and-query/tls.enabled) are specified. The 'url' property takes precedence and overrides: host port path-and-query tls.enabled"));
	}

	@Test
	public void shouldNotWarnAboutBlankSettings() {

		// act

		var endpoint = HttpEndpointUtils.resolveEndpoint(configuration(Map.of("url", "http://api.example/events", "host", " ", "path-and-query", " ", "tls.version", "TLSv1.3")), tls(false));

		// assert

		assertThat(endpoint.hasHost()).isFalse();
		assertThat(endpoint.hasPort()).isFalse();
		assertThat(endpoint.hasPath()).isFalse();
		assertThat(endpoint.hasTlsEnabled()).isFalse();
		assertThat(logRecords).isEmpty();
	}

	@Test
	public void shouldAskForTheRootWhenTheUrlHasNoPath() {

		// act

		var bare = HttpEndpointUtils.resolveEndpoint(configuration(Map.of("url", "http://api.example")), tls(false));
		var withSlash = HttpEndpointUtils.resolveEndpoint(configuration(Map.of("url", "http://api.example/")), tls(false));
		var withQuery = HttpEndpointUtils.resolveEndpoint(configuration(Map.of("url", "http://api.example?x=1")), tls(false));

		// assert

		assertThat(bare.pathAndQuery()).isEqualTo("/");
		assertThat(bare.url()).isEqualTo("http://api.example:80");
		assertThat(withSlash.pathAndQuery()).isEqualTo("/");
		assertThat(withSlash.url()).isEqualTo("http://api.example:80");
		assertThat(withQuery.pathAndQuery()).isEqualTo("/?x=1");
		assertThat(withQuery.url()).isEqualTo("http://api.example:80/?x=1");
	}

	@Test
	public void shouldLeaveOutAnEmptyQuery() {

		// act

		var endpoint = HttpEndpointUtils.resolveEndpoint(configuration(Map.of("url", "http://api.example/events?")), tls(false));

		// assert

		assertThat(endpoint.pathAndQuery()).isEqualTo("/events");
		assertThat(endpoint.url()).isEqualTo("http://api.example:80/events");
	}

	@Test
	public void shouldAcceptAnIpv6Address() {

		// act

		var endpoint = HttpEndpointUtils.resolveEndpoint(configuration(Map.of("url", "http://[::1]:8080/events")), tls(false));

		// assert

		assertThat(endpoint.host()).isEqualTo("[::1]");
		assertThat(endpoint.port()).isEqualTo(8080);
		assertThat(endpoint.url()).isEqualTo("http://[::1]:8080/events");
	}

	@Test
	public void shouldTurnTlsOnWithTheOtherTlsSettings() {

		// arrange

		var configuration = configuration(Map.of("url", "https://api.example/events", "tls.enabled", false, "tls.verify-hostname", true));

		// act

		var endpoint = HttpEndpointUtils.resolveEndpoint(configuration, tls(false));

		// assert

		assertThat(endpoint.tls().isEnabled()).isTrue();
		assertThat(endpoint.tls().isVerifyHostname()).isTrue();
		assertThat(endpoint.tls().getKeyStoreAndTrustStoreSSLContext()).isNotNull();
		assertThat(endpoint.tlsConfig().getMap()).isEqualTo(Map.of("enabled", "true", "verify-hostname", "true"));
		assertThat(configuration.getBoolean("tls.enabled")).isFalse();
	}

	@Test
	public void shouldTurnTlsOffForAnHttpUrl() {

		// act

		var endpoint = HttpEndpointUtils.resolveEndpoint(configuration(Map.of("url", "http://api.example/events", "tls.enabled", true)), tls(true));

		// assert

		assertThat(endpoint.tls().isEnabled()).isFalse();
		assertThat(endpoint.tlsFromUrl()).isFalse();
		assertThat(endpoint.tlsConfig().getMap()).isEqualTo(Map.of("enabled", "false"));
		assertThat(endpoint.scheme()).isEqualTo("http");
		assertThat(endpoint.port()).isEqualTo(80);
	}

	@Test
	public void shouldKeepTheTlsMaterialWhenTlsIsAlreadyOn() {

		// arrange

		var tls = tls(true);

		// act

		var endpoint = HttpEndpointUtils.resolveEndpoint(configuration(Map.of("url", "https://api.example:8443/events")), tls);

		// assert

		assertThat(endpoint.tls()).isSameAs(tls);
		assertThat(endpoint.tlsConfig()).isNull();
		assertThat(endpoint.port()).isEqualTo(8443);
	}

	@Test
	public void shouldUseTheDefaultPortsAndTheRootWithoutUrl() {

		// arrange

		var tls = tls(true);

		// act

		var plain = HttpEndpointUtils.resolveEndpoint(configuration(Map.of("host", "api.example")), tls(false));
		var secure = HttpEndpointUtils.resolveEndpoint(configuration(Map.of("host", "api.example", "path-and-query", " ")), tls);

		// assert

		assertThat(plain.url()).isEqualTo("http://api.example:80");
		assertThat(plain.port()).isEqualTo(80);
		assertThat(plain.pathAndQuery()).isEqualTo("/");
		assertThat(secure.url()).isEqualTo("https://api.example:443");
		assertThat(secure.port()).isEqualTo(443);
		assertThat(secure.scheme()).isEqualTo("https");
		assertThat(secure.pathAndQuery()).isEqualTo("/");
		assertThat(secure.tls()).isSameAs(tls);
	}

	@Test
	public void shouldFindPlaceholdersInTheSettings() {

		// act

		var inPath = HttpEndpointUtils.resolveEndpoint(configuration(Map.of("host", "api.example", "path-and-query", "${realmLowerCase}/events")), tls(false));
		var inHost = HttpEndpointUtils.resolveEndpoint(configuration(Map.of("url", "https://${realmLowerCase}.example/events?type=${eventTypeKebabCase}")), tls(true));

		// assert

		assertThat(inPath.url()).isEqualTo("http://api.example:80/${realmLowerCase}/events");
		assertThat(inPath.urlTemplated()).isTrue();
		assertThat(inHost.url()).isEqualTo("https://${realmLowerCase}.example/events?type=${eventTypeKebabCase}");
		assertThat(inHost.urlFromConfig()).isEqualTo("https://${realmLowerCase}.example/events?type=${eventTypeKebabCase}");
		assertThat(inHost.urlTemplated()).isTrue();
	}

	@Test
	public void shouldAcceptTheLowestAndTheHighestPort() {

		// act

		var lowest = HttpEndpointUtils.resolveEndpoint(configuration(Map.of("host", "api.example", "port", 1)), tls(false));
		var highest = HttpEndpointUtils.resolveEndpoint(configuration(Map.of("host", "api.example", "port", 65535)), tls(false));
		var lowestInUrl = HttpEndpointUtils.resolveEndpoint(configuration(Map.of("url", "http://api.example:1/events")), tls(false));

		// assert

		assertThat(lowest.port()).isEqualTo(1);
		assertThat(highest.port()).isEqualTo(65535);
		assertThat(lowestInUrl.port()).isEqualTo(1);
	}

	@Test
	public void shouldRejectAnImpossiblePort() {

		for (var port : new int[] { -1, 0, 65536 }) {

			// act

			var thrown = resolveAndFail(Map.of("host", "api.example", "port", port));

			// assert

			assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("port must be between 1 and 65535");
		}
	}

	@Test
	public void shouldRequireAHost() {

		// act

		var missing = resolveAndFail(Map.of("port", 8080));
		var blank = resolveAndFail(Map.of("host", " "));
		var missingInUrl = resolveAndFail(Map.of("url", "http:///events"));

		// assert

		assertThat(missing).isInstanceOf(IllegalStateException.class).hasMessage("host is required");
		assertThat(blank).isInstanceOf(IllegalStateException.class).hasMessage("host is required");
		assertThat(missingInUrl).isInstanceOf(IllegalStateException.class).hasMessage("url must contain a valid host");
	}

	@Test
	public void shouldRejectAUrlWithoutScheme() {

		// act

		var thrown = resolveAndFail(Map.of("url", "api.example/events"));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("url scheme must be 'http' or 'https'");
	}

	@Test
	public void shouldRejectAUrlThatCannotBeRead() {

		// act

		var thrown = resolveAndFail(Map.of("url", "http://api.example/a b"));

		// assert

		assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	public void shouldThrowWhenConfigurationNull() {

		// act

		var thrown = catchThrowable(() -> HttpEndpointUtils.resolveEndpoint(null, tls(false)));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("configuration is required");
	}

	@Test
	public void shouldThrowWhenTlsNull() {

		// act

		var thrown = catchThrowable(() -> HttpEndpointUtils.resolveEndpoint(configuration(Map.of("url", "http://api.example")), null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("tls is required");
	}

	@Test
	public void shouldWarnAboutCredentialsInTheUrl() {

		// arrange

		try (var warnings = mockStatic(HeaderUtils.class)) {

			// act

			HttpEndpointUtils.resolveEndpoint(new MapConfiguration(new HashMap<>(Map.of("url", "http://alice:secret@api.example/events"))), TlsMaterial.builder().build());

			// assert

			warnings.verify(() -> HeaderUtils.warnAboutCredentialsInUrl(eq(URI.create("http://alice:secret@api.example/events")), eq("authentication-type=basic with basic-username and basic-password"), any()));
		}
	}
}
