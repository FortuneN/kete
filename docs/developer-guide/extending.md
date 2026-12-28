# Extending KETE

Add custom destinations, serializers, matchers, and certificate loaders to KETE.

!!! note "Build your component into KETE's jar"
    A separate jar in `providers/` does not work: KETE scans only its own package, and the library types in its classes have been moved to other package names in the finished jar (`kete.org.apache…`). Fork the repository, add your class under `io.github.fortunen.kete`, and build `kete.jar` yourself.

Component names must be lower case and unique among all components, not only among those of the same type.

---

## Adding a New Destination

A destination consists of three classes. The first two say *what* happens, the third knows *how*:

| Class | Package | Job |
|-------|---------|-----|
| `MySystemDestinationConfig` | `destinations.mysystem` | Reads and checks the settings |
| `MySystemDestination` | `destinations.mysystem` | Connects, sends, reports its health and closes. Reads like a recipe |
| `MySystemUtils` | `utils` | Everything that needs knowledge of the client library or the protocol |

`postgresql-notify` is the smallest complete example: `PostgresqlNotifyDestinationConfig`, `PostgresqlNotifyDestination` and `PostgresqlUtils`. For a system that KETE already talks to, extend the existing helper class, as `postgresql-pgmq` does.

### 1. Create the Config Class

One line per setting: read it, trim it, check it. The name of the setting is a constant, so the line needs no comment. Comments are for reasons and facts that the code does not show, such as `// -1 means no expiry`.

```java
package io.github.fortunen.kete.destinations.mysystem;

import io.github.fortunen.kete.DestinationConfig;
import io.github.fortunen.kete.utils.MySystemUtils;
import io.github.fortunen.kete.utils.TemplateUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
public class MySystemDestinationConfig extends DestinationConfig {

	public static final String HOST = "host";
	public static final String PORT = "port";
	public static final String TOPIC = "topic";
	public static final int DEFAULT_PORT = 8080;
	public static final int DEFAULT_TIMEOUT_SECONDS = 10;
	public static final String TIMEOUT_SECONDS = "timeout-seconds";

	private int port;
	private String host;
	private String topic;
	private int timeoutSeconds;
	private boolean isTopicTemplated;
	private MySystemUtils.Settings connectionSettings;

	@Override
	protected void doInitialize() {

		ValidationUtils.requireNonNull(configuration, "configuration is required");

		host = ValidationUtils.requireNonBlank(configuration.getString(HOST, "").trim(), HOST + " is required");
		port = ValidationUtils.requireValidPort(configuration.getInt(PORT, DEFAULT_PORT), PORT);
		topic = ValidationUtils.requireNonBlank(configuration.getString(TOPIC, "").trim(), TOPIC + " is required");
		timeoutSeconds = ValidationUtils.requireGreaterThan(configuration.getInt(TIMEOUT_SECONDS, DEFAULT_TIMEOUT_SECONDS), 0, TIMEOUT_SECONDS + " must be greater than 0");

		isTopicTemplated = TemplateUtils.containsTemplate(topic);
		connectionSettings = new MySystemUtils.Settings(host, port, timeoutSeconds);
	}
}
```

The base class has already read the settings that all destinations share: `tls`, `customHeaders`, `authenticationType`, the pool, and the encodings.

### 2. Create the Helper Class

Small static methods with a clear name, and a record for the settings, so that a call does not need ten arguments. A helper class knows nothing about destinations.

```java
package io.github.fortunen.kete.utils;

import com.example.mysystem.MyClient;

import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.TlsMaterial;

public final class MySystemUtils {

	private MySystemUtils() {}

	public record Settings(String host, int port, int timeoutSeconds) {}

	public static MyClient connect(Settings settings, TlsMaterial tls) {

		ValidationUtils.requireNonNull(settings, "settings is required");
		ValidationUtils.requireNonNull(tls, "tls is required");

		var client = new MyClient(settings.host(), settings.port());

		client.setTimeout(settings.timeoutSeconds() * 1000);

		if (tls.isEnabled()) {
			client.enableTls(tls.getKeyStoreAndTrustStoreSSLContext());
		}

		try {
			client.connect();
		} catch (RuntimeException exception) {
			ValidationUtils.tryClose(client, "client");
			throw exception;
		}

		return client;
	}

	public static void publish(MyClient client, String topic, EventMessage message, byte[] payload) {

		ValidationUtils.requireNonNull(client, "client is required");
		ValidationUtils.requireNonNull(message, "message is required");

		client.publish(topic, message.contentType(), payload);
	}
}
```

### 3. Create the Destination Class

```java
package io.github.fortunen.kete.destinations.mysystem;

import com.example.mysystem.MyClient;

import io.github.fortunen.kete.Component;
import io.github.fortunen.kete.Destination;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.MySystemUtils;
import io.github.fortunen.kete.utils.TemplateUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
@Component(name = "my-system")
public class MySystemDestination extends Destination<MySystemDestinationConfig> {

	private String topic;
	private MyClient client;
	private boolean isTopicTemplated;

	@Override
	public void doInitialize() {

		ValidationUtils.requireNonNull(config, "config is required");

		topic = config.getTopic();
		isTopicTemplated = config.isTopicTemplated();
		client = MySystemUtils.connect(config.getConnectionSettings(), config.getTls());
	}

	@Override
	public boolean isHealthy() {
		return ValidationUtils.isNotNull(client) && client.isConnected();
	}

	@Override
	public void doSend(EventMessage message) {

		ValidationUtils.requireNonNull(message, "message is required");

		var actualTopic = isTopicTemplated ? TemplateUtils.substitute(topic, message) : topic;

		MySystemUtils.publish(client, actualTopic, message, encodePayload(message.eventBody()));
	}

	@Override
	public void doClose() {
		ValidationUtils.tryClose(client, "client");
	}
}
```

### 4. Key Points

| Aspect | Details |
|--------|---------|
| `@Component(name = "xxx")` | The name becomes `destination.kind` value |
| Scope | Destinations are TRANSIENT (a new instance for every pooled object, up to `pool.max-total` per route) |
| `config` field | Automatically populated before `doInitialize()` is called |
| `doInitialize()` | Called each time the pool creates an instance; set up connections here. Keep every client in its field before the next step that can fail: when `doInitialize()` throws, `doClose()` is called and closes what the fields hold |
| `doSend(EventMessage)` | Called for each event, send the message here. Let exceptions pass: KETE then discards the instance, and sends the event again if the route has [retry](../user-guide/retry.md) enabled |
| `isHealthy()` | Cheap connection-state check used by the pool on borrow/return; must not perform I/O |
| `doClose()` | Called by the pool when the instance is destroyed (invalidated, evicted or pool closed); must not throw |
| Helper class | One [unit test](test-patterns-and-conventions.md) class per method. [`run-mutation-tests.ps1 -Classes MySystemUtils`](scripts/run-mutation-tests.md) shows what the tests do not notice |

### 5. Use the Destination

```bash
kete.routes.my-route.destination.kind=my-system
kete.routes.my-route.destination.host=example.com
kete.routes.my-route.destination.port=9090
kete.routes.my-route.destination.topic=events
```

---

## Adding a New Serializer

### 1. Create the Class

```java
package io.github.fortunen.kete.serializers;

import io.github.fortunen.kete.Component;
import io.github.fortunen.kete.Serializer;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import org.keycloak.events.Event;
import org.keycloak.events.admin.AdminEvent;

@Data
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
@Component(name = "my-format", scope = Component.SINGLETON)
public class MySerializer extends Serializer {

    private String contentType = "application/my-format";
    
    @Override
    public byte[] serialize(Event event) {
        return formatEvent(event).getBytes();
    }
    
    @Override
    public byte[] serialize(AdminEvent adminEvent) {
        return formatAdminEvent(adminEvent).getBytes();
    }
    
    private String formatEvent(Event event) {
        // Your serialization logic
        return "...";
    }
    
    private String formatAdminEvent(AdminEvent adminEvent) {
        // Your serialization logic
        return "...";
    }
}
```

### 2. Key Points

| Aspect | Details |
|--------|---------|
| Scope | SINGLETON (one instance shared across all routes). A serializer that reads settings of its route must be TRANSIENT, like `template` |
| `contentType` | Set the MIME type via field initialization |
| Thread-safe | Serializers must be thread-safe |

### 3. Use the Serializer

```bash
kete.routes.my-route.serializer.kind=my-format
```

---

## Adding a New Matcher

### 1. Create the Class

```java
package io.github.fortunen.kete.matchers;

import io.github.fortunen.kete.Component;
import io.github.fortunen.kete.Matcher;

@Component(name = "my-matcher")
public class MyMatcher extends Matcher {

    private MyPatternEngine engine;
    
    @Override
    public void initialize() {
        // pattern field is inherited, contains the user's pattern
        this.engine = MyPatternEngine.compile(pattern);
    }
    
    @Override
    public boolean matches(String eventType) {
        return engine.matches(eventType);
    }
}
```

### 2. Key Points

| Aspect | Details |
|--------|---------|
| `pattern` field | Inherited, contains the user's pattern |
| `not` field | Inherited, indicates if result should be negated |
| `accept()` method | Already implemented, calls `matches()` XOR `not` |
| Matching | Case-insensitive by convention |

### 3. Use the Matcher

```bash
kete.routes.my-route.event-matchers.filter=my-matcher:PATTERN_HERE
kete.routes.my-route.event-matchers.exclude=my-matcher:not:PATTERN_HERE
```

---

## Adding a New Certificate Loader

### 1. Create the Class

```java
package io.github.fortunen.kete.certificateloaders;

import io.github.fortunen.kete.CertificateLoader;
import io.github.fortunen.kete.Component;
import java.security.KeyStore;
import lombok.SneakyThrows;

@Component(name = "my-loader")
public class MyCertificateLoader extends CertificateLoader {

    @Override
    public void initialize() {
        // Validate configuration properties
    }
    
    @Override
    @SneakyThrows
    public void loadKeyStore(KeyStore keyStore, char[] password) {
        // The keyStore is not loaded yet
        keyStore.load(null, password);
        String source = configuration.getString("source");
        // ... parse and add entries to keyStore
    }
}
```

### 2. Key Points

| Aspect | Details |
|--------|---------|
| `configuration` | Access loader-specific properties |
| `keyStore` parameter | Not loaded yet: call `keyStore.load(null, password)` or `load(stream, password)` before adding entries |
| `password` parameter | Use for private key entries |

### 3. Use the Loader

```bash
kete.routes.my-route.destination.tls.trust-store.loader.kind=my-loader
kete.routes.my-route.destination.tls.trust-store.loader.source=/path/to/source
```

---

## Adding a Content Encoding or Content Transfer Encoding

Content encodings (`ContentEncoding`: `encode(byte[])` / `decode(byte[])`) and content transfer encodings (`ContentTransferEncoding`, same two methods) are components as well:

```java
@Component(name = "my-encoding")
public class MyContentEncoding extends ContentEncoding {

    @Override
    public byte[] encode(byte[] bytes) { ... }

    @Override
    public byte[] decode(byte[] bytes) { ... }
}
```

The component name becomes the value of `destination.content-encoding` / `destination.content-transfer-encoding`. Encodings are only applied by the destinations that call `encodePayload()` (see [Content Encodings](../user-guide/content-encodings/overview.md#supported-destinations)).

## Component Discovery

Components are discovered automatically at startup:

1. `IocUtils` scans the `io.github.fortunen.kete` package
2. Classes annotated with `@Component` are registered
3. SINGLETON components are instantiated immediately
4. TRANSIENT components are instantiated on demand

No additional registration is required—just add the `@Component` annotation.

---

## EventMessage Reference

The `EventMessage` record carries event data through the pipeline:

```java
public record EventMessage(
    String realm,           // Keycloak realm name
    String eventId,         // Unique event identifier
    byte[] eventBody,       // Serialized event content
    String eventType,       // Event type (e.g., LOGIN, LOGOUT)
    String contentType,     // MIME type from serializer
    String resourceType,    // Admin event resource type
    String kind,            // "EVENT" or "ADMIN_EVENT"
    String operationType,   // Admin event operation
    String result           // Event result (e.g., SUCCESS, ERROR)
) {
    // Helper methods — case conversions (cached, except eventId)
    String kindLowerCase();             // "event" or "admin_event"
    String kindUpperCase();             // "EVENT" or "ADMIN_EVENT"
    String kindKebabCase();             // "event" or "admin-event"
    String kindPascalCase();            // "Event" or "AdminEvent"
    String kindCamelCase();             // "event" or "adminEvent"
    String eventIdLowerCase();          // Lowercase event ID (uncached)
    String eventIdUpperCase();          // Uppercase event ID (uncached)
    String realmLowerCase();            // "master" or "my_realm"
    String realmUpperCase();            // "MASTER" or "MY_REALM"
    String realmKebabCase();            // "master" or "my-realm"
    String realmPascalCase();           // "Master" or "MyRealm"
    String realmCamelCase();            // "master" or "myRealm"
    String eventTypeLowerCase();        // "login_error"
    String eventTypeUpperCase();        // "LOGIN_ERROR"
    String eventTypeKebabCase();        // "login-error"
    String eventTypePascalCase();       // "LoginError"
    String eventTypeCamelCase();        // "loginError"
    String resourceTypeLowerCase();     // "realm_role"
    String resourceTypeUpperCase();     // "REALM_ROLE"
    String resourceTypeKebabCase();     // "realm-role"
    String resourceTypePascalCase();    // "RealmRole"
    String resourceTypeCamelCase();     // "realmRole"
    String operationTypeLowerCase();    // "create"
    String operationTypeUpperCase();    // "CREATE"
    String operationTypeKebabCase();    // "create"
    String operationTypePascalCase();   // "Create"
    String operationTypeCamelCase();    // "create"
    String resultLowerCase();           // "success"
    String resultUpperCase();           // "SUCCESS"
    String resultKebabCase();           // "success"
    String resultPascalCase();          // "Success"
    String resultCamelCase();           // "success"
    byte[] kindBytes();                // UTF-8 bytes for headers
    byte[] eventTypeBytes();            // UTF-8 bytes for headers
    byte[] contentTypeBytes();          // UTF-8 bytes for headers
}
```

---

## Testing New Components

### Unit Tests

Follow the project's [test patterns](test-patterns-and-conventions.md):

```java
package io.github.fortunen.kete.unittests.destinationconfigs.mydestinationconfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.Map;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.destinations.mydestination.MyDestinationConfig;

public class initializeTests {

    @Test
    public void shouldInitialize() {
    
        // arrange
        
        var config = new MyDestinationConfig();
        config.setConfiguration(new MapConfiguration(Map.of("kind", "my-destination", "host", "localhost", "topic", "events")));
        
        // act
        
        config.initialize();
        
        // assert
        
        assertThat(config.getHost()).isEqualTo("localhost");
        assertThat(config.getPort()).isEqualTo(8080);
    }
    
    @Test
    public void shouldThrowWhenHostMissing() {
    
        // arrange
        
        var config = new MyDestinationConfig();
        config.setConfiguration(new MapConfiguration(Map.of("kind", "my-destination", "topic", "events")));
        
        // act
        
        var thrown = catchThrowable(() -> config.initialize());
        
        // assert
        
        assertThat(thrown)
            .hasMessage("host is required");
    }
}
```

### Integration Tests

Use Testcontainers for integration testing. The scripts run only `io.github.fortunen.kete.unittests.**` and `io.github.fortunen.kete.integrationtests.**`, so keep the tests in those packages:

```java
package io.github.fortunen.kete.integrationtests.mydestination;

public class sendTests {

    @Test
    public void shouldSend_NonTls() {
        try (var myService = new GenericContainer<>("my-service:1.0").withExposedPorts(8080)) {
            myService.start();
            
            var config = new MyDestinationConfig();
            config.setConfiguration(new MapConfiguration(Map.of(
                "kind", "my-destination",
                "host", myService.getHost(),
                "port", myService.getMappedPort(8080),
                "topic", "events")));
            config.initialize();
            
            var destination = new MyDestination();
            destination.setConfig(config);
            destination.initialize();
            
            // ... send an event and check that the service received it
            
            destination.close();
        }
    }
}
```

---

## See Also

- [Component Scopes](component-scopes.md) — SINGLETON vs TRANSIENT
- [Architecture](architecture.md) — System design overview
- [Test Patterns](test-patterns-and-conventions.md) — Testing conventions

