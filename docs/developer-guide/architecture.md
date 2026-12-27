# Architecture

## Overview

KETE follows a pipeline architecture for processing Keycloak events:

```
Keycloak Event → Provider → Serializer → Routes[] → (Matchers → Destination)
```

### Core Flow

1. **Keycloak generates an Event or AdminEvent**
2. **ProviderFactory receives the event** via EventListenerTransaction
3. **On transaction commit**, events are processed in parallel (virtual threads from Java 24, platform threads below)
4. **The event is serialized** once per distinct serializer
5. **Each route evaluates its matchers** against the realm and event type
6. **Serialized messages are sent** to the route's destination

### Dependency Injection

KETE uses a lightweight, custom dependency injection system (`IocUtils`) instead of heavyweight frameworks like Spring or CDI:

**Why Custom DI?**
- **Simplicity**: Our needs are straightforward—scan for `@Component`, instantiate singletons
- **No Framework Overhead**: Keycloak already loads the JVM; adding Spring/CDI would be excessive
- **Fast Startup**: Minimal reflection, no XML parsing, no proxy generation
- **Keycloak Native**: Works seamlessly as a Keycloak provider extension without conflicts

The implementation (`IocUtils`) is ~80 lines of code that:
1. Scans `io.github.fortunen.kete` package for `@Component` annotations
2. Registers SINGLETON and TRANSIENT scopes
3. Instantiates components through their public no-args constructor (there is no dependency injection)

This approach keeps the plugin lightweight while still providing clean component management.



## Design Principles

### Destination Isolation

No destination may force architectural changes beyond its own boundaries. The shared architecture — base classes, pipeline, serializers, matchers, pooling, DI, config loading — exists to serve all destinations equally.

If a destination's requirements cannot be met within its own package (`Destination.java`, `DestinationConfig.java`, and destination-specific utilities), then that destination is not supported. We would sooner drop a destination than allow it to pollute the shared architecture.

**Rules:**

- No shared class modifications to accommodate a single destination
- No `if destination is X` branches in shared code — if you're writing conditional logic in a base class for one destination's quirk, the design is wrong
- Utility classes shared between related destinations are fine (e.g., a signing utility shared between two destinations from the same vendor), but they live in `utils/` and have zero knowledge of the destination classes that call them
- This applies to all layers: source code, config validation, serialization, test infrastructure, documentation tooling

**Why this matters:**

- KETE has 32 destinations (and counting). If one gets a shared-code exception, every future destination will argue "just this one thing." The shared code becomes a graveyard of special cases.
- Every shared-code change is a regression risk across ALL destinations. A tweak for one could break any of the others.
- The principle is already proven — destinations with complex auth, custom signing, and credential lifecycle all work today without touching shared code. No destination is different.
- This is the same constraint every serious plugin system enforces: VS Code extensions can't modify VS Code core, browser extensions can't modify the engine, Keycloak providers can't modify Keycloak internals. KETE destinations can't modify the KETE pipeline.
- "We'd sooner drop a destination" sounds harsh in isolation, but it's the only statement strong enough to prevent erosion. A softer version like "try to avoid" becomes "well, just this once" on the first hard case. If a destination genuinely can't work within its own boundary, that's a signal it doesn't belong — not a reason to weaken the architecture for everything else.



## Event Processing

### Transaction Support

Events are wrapped in Keycloak's `EventListenerTransaction`:

- Events are queued during the Keycloak transaction
- On commit: Consumer/BiConsumer callbacks are invoked
- On rollback: Events are discarded

This keeps the events of rolled-back operations away from the destinations. Error events such as `LOGIN_ERROR` are written by Keycloak in a transaction of their own and are therefore sent as well, see [Transaction Support](transaction-support.md).

### Route Matching Algorithm

1. Serialize the event once per distinct serializer (on a thread per serializer)
2. For each route of that serializer (on its own thread): check the realm matchers, then the event matchers (both results cached per route)
3. Matching routes send the pre-serialized message to their destination pool
4. Apply retry if configured

Serialization therefore happens before matching — every event in a routed realm is serialized by every distinct serializer, even when no route accepts it.



## Threading Model

### Thread Stages

| Stage | Thread Type | Description |
|-------|-------------|-------------|
| Event Reception | Keycloak transaction thread | Event received from Keycloak |
| Transaction Commit | Same thread | Triggers event processing |
| Event Processing | Thread per event and serializer, then thread per event and route (virtual from Java 24) | Serialization, then parallel destination delivery |
| Destination Pooling | Apache Commons Pool2 | Thread-safe client reuse |

### Executor Threads

- Used for parallel destination delivery
- Executor created when `ProviderFactory` is instantiated (field initializer)
- Java 24 and later: `Executors.newVirtualThreadPerTaskExecutor()`
- Below Java 24: `Executors.newCachedThreadPool()` of daemon platform threads that do not inherit inheritable thread locals; idle threads end after 60 seconds
- Why the split: below Java 24 a virtual thread that blocks inside `synchronized` pins its carrier thread ([JEP 491](https://openjdk.org/jeps/491)). Client libraries do this during connection set-up (Kafka registers each client inside a `static synchronized` method that logs, and the log write waits on Keycloak's console handler lock), and once every carrier is pinned no event is delivered again until Keycloak restarts
- The initialization retry scheduler follows the same rule



## Performance Optimizations

### 1. Matcher Result Caching

- Two caches, one behind `Route.acceptRealm()` and one behind `Route.acceptEvent()`
- Max 1,000 entries per cache per route
- Cache key: realm name or event type string
- O(1) lookup after first match

### 2. Template Result Caching

- Cache in TemplateUtils
- Max 10,000 entries
- Cache key: template + message properties
- Reduces string interpolation overhead

### 3. Serializer Singletons

- 10 of 13 serializers are SINGLETON scoped (TemplateSerializer, MultipartFormSerializer, and UrlEncodedFormSerializer are TRANSIENT)
- ObjectWriter instances are thread-safe
- One serializer instance shared across routes (except the three TRANSIENT serializers)

### 4. Destination Pooling

**All destinations use Apache Commons Pool2 for connection/client pooling.** This is a deliberate architectural decision to ensure consistency, maintainability, and predictable behavior across all destination types.

#### Why Standardized Pooling?

1. **Virtual Thread Compatibility**: ThreadLocal-based approaches cause unbounded connection growth with virtual threads (fire-and-forget threads don't trigger cleanup)
2. **Consistency**: One pooling pattern to understand, test, and debug across all destinations
3. **Predictable Resource Usage**: Fixed pool sizes prevent broker connection sprawl
4. **No Special Cases**: Even when underlying libraries have their own pooling (e.g., HttpClient, KafkaProducer), we wrap them in Commons Pool2 for uniformity

#### Pool Configuration

Pool sizes are configurable per route via `pool.*` properties:

```bash
kete.routes.myroute.destination.pool.min-idle=1     # Default: 1
kete.routes.myroute.destination.pool.max-idle=10    # Default: 10
kete.routes.myroute.destination.pool.max-total=20   # Default: 20
```

| Setting | Default | Rationale |
|---------|---------|-----------|
| `pool.min-idle` | 1 | Warm pool for typical workloads |
| `pool.max-idle` | 10 | Limit idle connections |
| `pool.max-total` | 20 | Prevent broker overload |
| `pool.block-when-exhausted` | true | Wait rather than fail |
| `pool.max-wait-seconds` | 30 | Bounded wait for an available instance (`-1` = wait indefinitely) |
| `pool.lifo` | true | Reuse the most recently returned instance |
| `pool.fairness` | false | No FIFO fairness for waiting borrowers |
| `pool.test-on-create` | true | Validate newly created instances |
| `pool.test-on-borrow` | true | Cull unhealthy instances at borrow (cheap `isHealthy()` state check; destinations without a lasting connection, such as HTTP and the cloud SDKs, always answer `true`) |
| `pool.test-on-return` | true | Cull instances whose connection died during send |
| `pool.test-while-idle` | true | Evictor validates idle instances |
| `pool.num-tests-per-eviction-run` | 3 | Instances checked per evictor run |
| `pool.time-between-eviction-runs-seconds` | 60 | Evictor interval |
| `pool.min-evictable-idle-time-seconds` | -1 | Hard idle eviction disabled |
| `pool.soft-min-evictable-idle-time-seconds` | 1800 | Idle instances above `min-idle` evicted after 30 minutes |

**Constraints:**
- `pool.min-idle` must be > 0
- `pool.max-idle` must be > 0
- `pool.max-total` must be > 0
- `pool.max-total` must be >= `pool.min-idle`
- `pool.max-wait-seconds` must be >= -1

#### Pooled Objects by Destination

All 32 destinations use Apache Commons Pool2. The pool holds `Destination` instances; each pooled instance owns its own client/connection object:

| Destination(s) | Pooled Object | Notes |
|----------------|---------------|-------|
| MQTT 3 | `MqttClient` (Paho v3) | Individual client instances |
| MQTT 5 | `MqttClient` (Paho v5) | Individual client instances |
| AMQP 0.9.1 | `Connection` + `Channel` | One connection and channel per pooled instance |
| AMQP 1.0 | `Connection` + `Session` + `MessageProducer` (Jakarta JMS) | One Qpid JMS connection per pooled instance |
| Kafka | `KafkaProducer` | Producer instances |
| HTTP | `HttpClient` | HTTP client instances |
| WebSocket, Socket.io, SignalR | Client session | Persistent connection instances |
| Redis Pub/Sub, Redis Stream | `StatefulRedisConnection` or, in cluster mode, `StatefulRedisClusterConnection` (Lettuce) | Redis client instances |
| PostgreSQL LISTEN/NOTIFY, PostgreSQL PGMQ | `Connection` (JDBC) | One database connection per pooled instance |
| SQL Server Service Broker | `Connection` (JDBC) and its socket | One database connection per pooled instance; the health check reads the socket |
| NATS, NATS JetStream | `Connection` | NATS connections |
| Pulsar | `PulsarClient` + `Producer` | One client and producer per pooled instance |
| STOMP | `StompConnection` (ActiveMQ) | STOMP connection over TCP or TLS |
| ZeroMQ | `ZMQ.Socket` | ZeroMQ socket instances |
| AWS (SNS, SQS, Kinesis, EventBridge) | SDK client | AWS service clients |
| Azure (Event Hubs, Service Bus, Event Grid, Storage Queue, Web PubSub) | SDK client | Azure service clients |
| GCP (Pub/Sub, Cloud Tasks) | SDK client | GCP service clients |
| gRPC | `ManagedChannel` | gRPC channel instances |
| SOAP | `HttpClient` | Java HTTP client instances |

#### Usage Pattern

```java
// Route.send(): borrow a Destination, return it on success, invalidate it on failure
var destination = pool.borrowObject();
try {
    destination.send(message);
    pool.returnObject(destination);
} catch (Exception exception) {
    pool.invalidateObject(destination);   // closes the instance; the next borrow creates a fresh one
    throw exception;
}
```

#### Lifecycle

- **Pool created**: In `Route.initializeDestinations()`, after `initializeConfig()` has validated the configuration
- **Test connection**: Borrow and return one object to verify connectivity
- **Pool closed**: In `close()` which closes all pooled objects

### 5. EventMessage Caching

- 6 LRU caches: BYTES, LOWERCASE, UPPERCASE, KEBAB, PASCAL, CAMEL
- Cached case transformations (lower, upper, kebab, pascal, camel) for all fields
- Cached byte[] conversions for headers
- Reduces repeated string operations



## Error Handling

### Initialization Errors

- Destination unreachable: logged at `WARN`; the route is kept and retried in the background after 30 seconds, then at doubling intervals up to 5 minutes
- Invalid destination settings: logged at `WARN`; the route is dropped and the others start
- Missing or unknown destination kind, unknown serializer or matcher kind, an unusable template, or an invalid match mode, pattern, `enabled` or retry value: Keycloak does not start (full list under [Delivery Semantics](../user-guide/routes.md#delivery-semantics))

### Message Delivery Errors

- **With retry** (default): Retry mechanism handles retries with configurable wait duration
- **Without retry**, or when all attempts failed: the event is dropped and the exception logged, at most one stack trace per route per minute
- Does not block other routes or events

### Connection Errors

| Destination | Recovery Strategy |
|-------------|-------------------|
| MQTT | Automatic reconnect enabled |
| RabbitMQ | Automatic recovery enabled |
| Kafka | Producer retries built-in |
| HTTP | Configurable route-level retry |



## Component Lifecycle

### Initialization Order

1. `init(Scope config)` - Basic initialization
2. `postInit(KeycloakSessionFactory)` - Register for PostMigrationEvent
3. `onEvent(PostMigrationEvent)` - Triggers run() after DB migration
4. `run(KeycloakSession)` - Parse config, initialize routes
5. `onEvent(RealmPostCreateEvent)` - Registers the listener on a realm created later

### Shutdown Order

1. `close()` - Called on Keycloak shutdown
2. Event executor shutdown: waits up to 30 seconds for deliveries under way, then cancels them and waits up to 30 seconds more. Events that have not been delivered by then are lost
3. All destinations closed (connections released)



## Configuration Loading

`ConfigurationUtils.createConfiguration` merges the Keycloak provider option names (`ScopeUtils.getPropertyNames`) with `System.getenv()` and then keeps the dotted `kete.` subset. Keycloak's Quarkus scope exposes provider options as dash-case `kc.spi-events-listener-kete-…` keys, so nothing from `keycloak.conf`, `--spi-…` flags or `-D` properties ever matches — **environment variables are the only effective source**.

Keycloak deprecated `Scope.getPropertyNames` in 26.3 and plans to remove it. `ScopeUtils.getPropertyNames` therefore looks the method up by reflection and, when it is missing or fails, reads the same names from Keycloak's own `Configuration` class and then from the MicroProfile configuration. Only when all three are missing does KETE continue with the environment variables alone. The source used is logged at debug level.

See [Configuration Reference](configuration.md) for details.



## Data Flow

### EventMessage Record

The immutable `EventMessage` record carries event data through the pipeline:

```java
record EventMessage(
    String realm,           // Keycloak realm name
    String eventId,         // Unique event identifier
    byte[] eventBody,       // Serialized event content
    String eventType,       // Event type (e.g., LOGIN, LOGOUT)
    String contentType,     // MIME type from serializer
    String resourceType,    // Admin event resource type
    String kind,            // "EVENT" or "ADMIN_EVENT"
    String operationType,   // Admin event operation (e.g., CREATE, UPDATE)
    String result           // "SUCCESS" or "ERROR"
)
```

### Helper Methods

EventMessage provides cached transformations for performance:

- `kindLowerCase()`, `kindUpperCase()` - Cached kind transformations
- `kindKebabCase()`, `kindPascalCase()`, `kindCamelCase()` - Cached kind case conversions
- `realmLowerCase()`, `realmUpperCase()` - Cached realm transformations
- `realmKebabCase()`, `realmPascalCase()`, `realmCamelCase()` - Cached realm case conversions
- `eventTypeLowerCase()`, `eventTypeUpperCase()` - Cached event type transformations
- `eventTypeKebabCase()`, `eventTypePascalCase()`, `eventTypeCamelCase()` - Cached event type case conversions
- `resourceTypeLowerCase()`, `resourceTypeUpperCase()` - Cached resource type transformations
- `resourceTypeKebabCase()`, `resourceTypePascalCase()`, `resourceTypeCamelCase()` - Cached resource type case conversions
- `operationTypeLowerCase()`, `operationTypeUpperCase()` - Cached operation type transformations
- `operationTypeKebabCase()`, `operationTypePascalCase()`, `operationTypeCamelCase()` - Cached operation type case conversions
- `resultLowerCase()`, `resultUpperCase()` - Cached result transformations
- `resultKebabCase()`, `resultPascalCase()`, `resultCamelCase()` - Cached result case conversions
- `kindBytes()`, `eventTypeBytes()`, `contentTypeBytes()` - UTF-8 byte arrays for headers

Case conversions assume `UPPER_UNDERSCORE` input (Keycloak's native format). For example, `LOGIN_ERROR` becomes `login-error` (kebab), `LoginError` (pascal), `loginError` (camel).

