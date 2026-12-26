# Routes

Routes are the heart of KETE. They define **what** events go **where**.

## What is a Route?

Think of a route like a mail forwarding rule:

> "When I get a LOGIN event from the master realm, convert it to JSON and send it to Kafka."

Every route has five parts:

| Part | What it does | Required? |
|------|--------------|:---------:|
| **Realm Matchers** | Which realms to listen to | No |
| **Event Matchers** | Which events to forward | No |
| **Serializer** | What format to use | No (JSON default) |
| **Destination** | Where to send events | ✅ Yes |
| **Retry** | Retry on failure | No |

## How Routes Work

```mermaid
flowchart LR
    E["📥 Event"] --> S["📝 Format"]
    S --> M{"🔍 Match?"}
    M -->|No| D["🗑️ Skip"]
    M -->|Yes| Dest["🚀 Send"]
```

1. **Event arrives** from Keycloak
2. **Serializer formats** — the event is serialized once per distinct serializer (JSON, XML, etc.)
3. **Matchers filter** — does this route want this event?
4. **Destination sends** — deliver to Kafka, RabbitMQ, etc.

## Quick Example

Send login events to Kafka:

```bash
kete.routes.logins.event-matchers.filter=glob:LOGIN*
kete.routes.logins.destination.kind=kafka
kete.routes.logins.destination.bootstrap.servers=kafka:9092
kete.routes.logins.destination.topic=login-events
```

Without matchers, a route accepts all events from all realms.

## Disabling Routes

Routes are enabled by default. To disable a specific route:

```bash
kete.routes.my-route.enabled=false
```

To disable KETE entirely, see [Enabling & Disabling](enabling-disabling.md).

## Delivery Semantics

- Delivery happens **after the Keycloak transaction commits**, asynchronously on a background executor (virtual threads on Java 24 and later, platform threads below) — events never block the Keycloak request, and routes do not see the events of rolled-back operations. Error events such as `LOGIN_ERROR` are sent in any case, because Keycloak writes them in a transaction of their own.
- Routes are independent: a failing route does not affect the others.
- There is no ordering guarantee, neither across routes nor within one. Events are sent at the same time over several connections, so two events that happen shortly after each other can arrive in either order, also in a FIFO queue or with an ordering key. A receiver that needs the order can sort by the `time` field of the events.
- Delivery is best-effort: after the route's [retry](retry.md) attempts are exhausted the event is dropped (there is no dead-letter queue) and logged at `WARN`, at most once per route per minute. The [metrics](observability.md) count every failure.
- Keycloak waits at start-up for the first connection attempt of every route; the attempts run in parallel. An unreachable destination therefore delays the start until its connection timeout ends: about 10 seconds for [Kafka](destinations/kafka.md), up to three times `connection-timeout-seconds` (30 seconds by default) for MQTT, and about 4.5 minutes by default for [Azure Event Hubs](destinations/azure-eventhubs.md). Allow for this in the start-up probe of your orchestrator. With OAuth on Pulsar, SignalR, Socket.IO or WebSocket the token is requested here as well: a token server that does not answer delays the start by `oauth.timeout-seconds` (30 by default), or by twice that when it cannot be reached or does not complete the TLS handshake.
- A route whose destination is unreachable at start-up logs `WARN Failed to initialize route : <name> (will retry in the background)` and is retried after 30 seconds, then at doubling intervals up to every 5 minutes, until it initializes; events for that route are not delivered until then and `kete.routes.failed` counts it. A route whose *destination settings* are invalid, for example a missing `host`, is dropped permanently and the remaining routes start normally. These mistakes stop Keycloak from starting, so that they are noticed: a missing `destination.kind`; an unknown destination, serializer or matcher kind; a matcher without a prefix such as `glob:` or without a pattern; an invalid match mode, pattern or `retry.*` value; a value of `enabled` that is neither `true` nor `false`; a `template` serializer without a template or with a file that cannot be read; an invalid `nesting-notation` of the form serializers.

## Route Properties

| Property | Default | Description |
|----------|---------|-------------|
| `kete.routes.<name>.enabled` | `true` | Enable/disable the route |
| `kete.routes.<name>.realm-matchers.<id>` | _(all realms)_ | Realm matcher — see [Matchers](matchers/overview.md) |
| `kete.routes.<name>.realm-match-mode` | `any` | `any` or `all` |
| `kete.routes.<name>.event-matchers.<id>` | _(all events)_ | Event matcher — see [Matchers](matchers/overview.md) |
| `kete.routes.<name>.event-match-mode` | `any` | `any` or `all` |
| `kete.routes.<name>.serializer.kind` | `json` | Serializer — see [Serializers](serializers/overview.md) |
| `kete.routes.<name>.serializer.*` | - | Serializer-specific properties |
| `kete.routes.<name>.destination.kind` | _(required)_ | Destination — see [Destinations](destinations/overview.md) |
| `kete.routes.<name>.destination.*` | - | Destination-specific properties |
| `kete.routes.<name>.destination.authentication-type` | - | Destination authentication method (values are destination-specific) |
| `kete.routes.<name>.destination.headers.<header>` | - | Custom headers (`eventkind`, `eventtype`, `contenttype` are reserved and ignored) |
| `kete.routes.<name>.destination.content-encoding` | - | `gzip` or `deflate` — see [Content Encodings](content-encodings/overview.md) |
| `kete.routes.<name>.destination.content-transfer-encoding` | - | `base64` — see [Content Transfer Encodings](content-transfer-encodings/overview.md) |
| `kete.routes.<name>.destination.tls.*` | - | TLS/mTLS — see [TLS & mTLS](destinations/overview.md#tls-mtls) |
| `kete.routes.<name>.destination.pool.*` | - | Destination pool — see [Destination Pool](destinations/overview.md#destination-pool) |
| `kete.routes.<name>.retry.*` | - | Retry — see [Retry](retry.md) |

## Multiple Routes

Define as many routes as you need. Each works independently:

```bash
# Route 1: Everything to Kafka
kete.routes.all.destination.kind=kafka
kete.routes.all.destination.bootstrap.servers=kafka:9092
kete.routes.all.destination.topic=all-events

# Route 2: Errors to webhook
kete.routes.alerts.event-matchers.filter=glob:*_ERROR
kete.routes.alerts.destination.kind=http
kete.routes.alerts.destination.url=https://alerts.example.com/hook
```

## Match Modes

When you have multiple matchers, you can control how they combine:

| Mode | Behavior |
|------|----------|
| `any` | Event matches if **any** matcher accepts it (default) |
| `all` | Event matches only if **all** matchers accept it |

```bash
# Match mode for realm matchers
kete.routes.strict.realm-match-mode=all

# Match mode for event matchers
kete.routes.strict.event-match-mode=all
```

### Example: Match Multiple Event Types (any)

```bash
# Match LOGIN OR LOGOUT events (default mode is 'any')
kete.routes.auth.event-matchers.login=glob:LOGIN*
kete.routes.auth.event-matchers.logout=glob:LOGOUT*
kete.routes.auth.destination.kind=kafka
kete.routes.auth.destination.bootstrap.servers=kafka:9092
kete.routes.auth.destination.topic=auth-events
```

### Example: Require All Conditions (all)

```bash
# Match only events that match BOTH patterns
kete.routes.strict.event-match-mode=all
kete.routes.strict.event-matchers.must-be-login=glob:LOGIN*
kete.routes.strict.event-matchers.must-not-error=glob:not:*_ERROR
kete.routes.strict.destination.kind=http
kete.routes.strict.destination.url=https://api.example.com/events
```

## Retry

Retry is enabled by default (3 attempts, 500ms between retries). Customize retry settings per route:

```bash
kete.routes.reliable.retry.max-attempts=5
kete.routes.reliable.retry.wait-duration=PT2S
```

See [Retry](retry.md) for full configuration options and duration formats.
