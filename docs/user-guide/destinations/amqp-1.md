# AMQP 1 Destination

Stream Keycloak events to AMQP 1 brokers.

| Property | Value |
|----------|-------|
| **`destination.kind`** | `amqp-1` |
| **Protocol** | AMQP 1.0 (JMS 2.0) |



## Compatible Systems

| System | Notes |
|--------|-------|
| **Apache ActiveMQ Artemis** | Primary target, full JMS 2.0 support |
| **RabbitMQ 4.0+** | Native AMQP 1.0 support (no plugin required); address a queue as `/queues/<queue>` and an exchange as `/exchanges/<exchange>/<routing-key>` |
| **Azure Service Bus** | Requires TLS (`tls.enabled=true`, port 5671) |
| **Azure Event Hubs** | Via AMQP 1.0 |
| **Apache Qpid** | Full AMQP 1.0 support |
| **Amazon MQ for ActiveMQ** | Managed ActiveMQ Classic |
| **Solace PubSub+** | Native AMQP 1.0 support |

This destination uses AMQP 1.0 (OASIS standard). For RabbitMQ 3.x or LavinMQ, see the [AMQP 0-9-1 destination](amqp-0.9.1.md) (`kind=amqp-0.9.1`).



## Example Configurations

=== "ActiveMQ Artemis"

    ```bash
    kete.routes.artemis.destination.kind=amqp-1
    kete.routes.artemis.destination.host=artemis.example.com
    kete.routes.artemis.destination.port=5672
    kete.routes.artemis.destination.username=admin
    kete.routes.artemis.destination.password=secret
    kete.routes.artemis.destination.destination-name=keycloak.events
    kete.routes.artemis.destination.destination-type=queue
    kete.routes.artemis.destination.delivery-mode=persistent
    ```

=== "Azure Service Bus"

    ```bash
    kete.routes.asb.destination.kind=amqp-1
    kete.routes.asb.destination.tls.enabled=true
    kete.routes.asb.destination.host=your-namespace.servicebus.windows.net
    kete.routes.asb.destination.port=5671
    kete.routes.asb.destination.username=your-policy-name
    kete.routes.asb.destination.password=your-policy-key
    kete.routes.asb.destination.destination-name=keycloak-events
    ```

=== "Amazon MQ (ActiveMQ)"

    ```bash
    kete.routes.amazonmq.destination.kind=amqp-1
    kete.routes.amazonmq.destination.host=your-broker.mq.region.amazonaws.com
    kete.routes.amazonmq.destination.port=5671
    kete.routes.amazonmq.destination.username=admin
    kete.routes.amazonmq.destination.password=secret
    kete.routes.amazonmq.destination.destination-name=keycloak.events
    kete.routes.amazonmq.destination.tls.enabled=true
    ```



## Features

- Standard JMS 2.0 over AMQP 1.0 protocol
- Queue and Topic support
- TLS/SSL support with mutual TLS (mTLS)
- Persistent and non-persistent delivery
- Priority and TTL configuration
- Username/password authentication
- Configurable idle timeout for connection keep-alive



## Configuration Properties

### Required Properties

| Property | Description | Example |
|----------|-------------|---------|
| `host` | AMQP broker hostname | `artemis.example.com` |
| `destination-name` | Queue or topic name (supports templating); for RabbitMQ use an address such as `/queues/keycloak-events` | `keycloak.${realmLowerCase}.events` |

### Optional Properties

| Property | Default | Description | Example |
|----------|---------|-------------|---------|
| `port` | `5672` (TCP) / `5671` (TLS) / `443` (WebSocket) | AMQP broker port | `5671` |
| `destination-type` | `queue` | Destination type: `queue` or `topic` | `topic` |
| `transport-type` | `amqp` | Transport: `amqp` or `amqp-web-sockets` | `amqp-web-sockets` |
| `username` | `""` | AMQP username | `admin` |
| `password` | `""` | AMQP password | `secret123` |
| `delivery-mode` | `persistent` | Message durability: `persistent` or `non-persistent` | `persistent` |
| `priority` | _(none)_ | Message priority (0-9, only applied when explicitly set) | `7` |
| `time-to-live-seconds` | `0` | Message TTL in seconds (0 = never expires) | `60` |
| `idle-timeout-seconds` | _(none: the client's 60)_ | Connection idle timeout in seconds: a connection on which the broker sends nothing for this long is treated as broken. `0` switches the check off | `30` |
| `send-timeout-seconds` | _(none — wait for the broker)_ | Seconds a synchronous send waits for the broker's acknowledgement before failing (`jms.sendTimeout`) — only applied when explicitly set. No effect with `delivery-mode=non-persistent`, which does not wait | `15` |
| `pool.min-idle` | `1` | Minimum idle connections in pool | `5` |
| `pool.max-idle` | `10` | Maximum idle connections in pool | `20` |
| `pool.max-total` | `20` | Maximum total connections in pool | `50` |
| `tls.*` | - | TLS/SSL configuration | See [TLS & mTLS](overview.md#tls-mtls) |

**Note**: Retry configuration (`retry.enabled`, `retry.max-attempts`, `retry.wait-duration`) is configured at the route level. See [Routes - Retry](../routes.md#retry) for details.

### Dynamic Destination Names (Templating)

The `destination-name` property supports template variables:

```bash
# Dynamic queue per realm
kete.routes.amqp.destination.destination-name=keycloak.${realmLowerCase}.events

# Dynamic queue per event type
kete.routes.amqp.destination.destination-name=keycloak.events.${eventTypeLowerCase}
```

Available variables: `${realmLowerCase}`, `${realmUpperCase}`, `${realmKebabCase}`, `${realmPascalCase}`, `${realmCamelCase}`, `${eventTypeLowerCase}`, `${eventTypeUpperCase}`, `${eventTypeKebabCase}`, `${eventTypePascalCase}`, `${eventTypeCamelCase}`, `${kindLowerCase}`, `${kindUpperCase}`, `${kindKebabCase}`, `${kindPascalCase}`, `${kindCamelCase}`, `${resourceTypeLowerCase}`, `${resourceTypeUpperCase}`, `${resourceTypeKebabCase}`, `${resourceTypePascalCase}`, `${resourceTypeCamelCase}`, `${operationTypeLowerCase}`, `${operationTypeUpperCase}`, `${operationTypeKebabCase}`, `${operationTypePascalCase}`, `${operationTypeCamelCase}`, `${resultLowerCase}`, `${resultUpperCase}`, `${resultKebabCase}`, `${resultPascalCase}`, `${resultCamelCase}`. The `${resourceType…}` and `${operationType…}` variables have a value only for admin events, see [Variables Without a Value](overview.md#variables-without-a-value)

### Custom Headers

Custom headers can be added to AMQP 1.0 messages:

```bash
kete.routes.amqp.destination.headers.source=keycloak
kete.routes.amqp.destination.headers.environment=production
```

Headers are sent as JMS message properties, so a name must be a valid Java identifier (letters, digits, `_` and `$`). A name with a hyphen, such as `X-Source`, makes every send fail.

They are sent alongside the standard `eventkind`, `eventtype` and `contenttype` properties that are always set (and win over custom headers with the same name).

### TLS Properties

See [TLS & mTLS](overview.md#tls-mtls) for full details on TLS options.

| Property | Default | Description |
|----------|---------|-------------|
| `tls.enabled` | `false` | Enable TLS (`amqps://`; default port becomes `5671`, or `443` for WebSockets) |
| `tls.verify-hostname` | `false` | Verify the broker hostname against its certificate |
| `tls.key-store.*` | - | Client certificate for mTLS |
| `tls.trust-store.*` | - | CA certificates |



## Delivery Modes

| Mode | Description | Use Case |
|------|-------------|----------|
| `persistent` | Messages survive broker restart | Audit logs, critical events |
| `non-persistent` | Messages lost on broker restart, and KETE does not wait for the broker's answer: an event that the broker refuses, or that is under way when the connection breaks, is lost without an error | High-throughput, non-critical events |



## Configuration Examples

### Example 1: Basic AMQP to ActiveMQ Artemis

```bash
kete.routes.artemis.destination.kind=amqp-1
kete.routes.artemis.realm-matchers.realm=list:master
kete.routes.artemis.event-matchers.filter=glob:*
kete.routes.artemis.destination.host=localhost
kete.routes.artemis.destination.port=5672
kete.routes.artemis.destination.destination-name=keycloak.events
kete.routes.artemis.destination.destination-type=queue
```

### Example 2: Azure Service Bus

```bash
kete.routes.azure-sb.destination.kind=amqp-1
kete.routes.azure-sb.realm-matchers.realm=list:master
kete.routes.azure-sb.retry.max-attempts=3
kete.routes.azure-sb.retry.wait-duration=PT1S
kete.routes.azure-sb.destination.host=your-namespace.servicebus.windows.net
kete.routes.azure-sb.destination.tls.enabled=true
kete.routes.azure-sb.destination.destination-name=keycloak-events
kete.routes.azure-sb.destination.destination-type=queue
kete.routes.azure-sb.destination.username=RootManageSharedAccessKey
kete.routes.azure-sb.destination.password=your-sas-key
kete.routes.azure-sb.destination.delivery-mode=persistent
```

### Example 3: Qpid Broker-J with Topics

```bash
kete.routes.qpid-topics.destination.kind=amqp-1
kete.routes.qpid-topics.realm-matchers.realm=list:master
kete.routes.qpid-topics.destination.host=qpid.local
kete.routes.qpid-topics.destination.port=5672
kete.routes.qpid-topics.destination.destination-name=keycloak.events.topic
kete.routes.qpid-topics.destination.destination-type=topic
kete.routes.qpid-topics.destination.username=admin
kete.routes.qpid-topics.destination.password=admin123
```

### Example 4: AMQP with Mutual TLS (mTLS) - File Path

```bash
kete.routes.secure-amqp.destination.kind=amqp-1
kete.routes.secure-amqp.realm-matchers.realm=list:master
kete.routes.secure-amqp.destination.host=secure-broker.example.com
kete.routes.secure-amqp.destination.port=5671
kete.routes.secure-amqp.destination.tls.enabled=true
kete.routes.secure-amqp.destination.destination-name=keycloak.events
kete.routes.secure-amqp.destination.destination-type=queue
# Client certificate authentication
kete.routes.secure-amqp.destination.tls.key-store.loader.kind=pkcs12-file-path
kete.routes.secure-amqp.destination.tls.key-store.loader.path=/path/to/client-keystore.p12
kete.routes.secure-amqp.destination.tls.key-store.password=keystorePassword
# Trust broker certificate
kete.routes.secure-amqp.destination.tls.trust-store.loader.kind=jks-file-path
kete.routes.secure-amqp.destination.tls.trust-store.loader.path=/path/to/truststore.jks
kete.routes.secure-amqp.destination.tls.trust-store.password=truststorePassword
```

### Example 5: AMQP with Mutual TLS (mTLS) - Base64 Encoded

```bash
kete.routes.secure-amqp-b64.destination.kind=amqp-1
kete.routes.secure-amqp-b64.realm-matchers.realm=list:master
kete.routes.secure-amqp-b64.destination.host=secure-broker.example.com
kete.routes.secure-amqp-b64.destination.port=5671
kete.routes.secure-amqp-b64.destination.tls.enabled=true
kete.routes.secure-amqp-b64.destination.destination-name=keycloak.events
kete.routes.secure-amqp-b64.destination.destination-type=queue
# Base64-encoded client certificate (PKCS12 keystore)
kete.routes.secure-amqp-b64.destination.tls.key-store.loader.kind=pkcs12-file-base64
kete.routes.secure-amqp-b64.destination.tls.key-store.loader.base64=MIIKegIBAzCCCj4GCSqGSIb3DQEHAaCCCi8EggorMII...
kete.routes.secure-amqp-b64.destination.tls.key-store.password=keystorePassword
# Base64-encoded CA trust store (JKS)
kete.routes.secure-amqp-b64.destination.tls.trust-store.loader.kind=jks-file-base64
kete.routes.secure-amqp-b64.destination.tls.trust-store.loader.base64=/u3+7QAAAAIAAAABAAAA...
kete.routes.secure-amqp-b64.destination.tls.trust-store.password=truststorePassword
```

**Tip**: Generate base64-encoded keystores:
```bash
# Linux/Mac
base64 -i client-keystore.p12 -o keystore-base64.txt
base64 -i truststore.jks -o truststore-base64.txt

# Windows PowerShell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("client-keystore.p12")) | Out-File keystore-base64.txt
[Convert]::ToBase64String([IO.File]::ReadAllBytes("truststore.jks")) | Out-File truststore-base64.txt
```

### Example 6: High-Priority Events with TTL

```bash
kete.routes.priority-events.destination.kind=amqp-1
kete.routes.priority-events.realm-matchers.realm=list:master
kete.routes.priority-events.event-matchers.login-error=glob:LOGIN_ERROR*
kete.routes.priority-events.event-matchers.verify-email=glob:VERIFY_EMAIL*
kete.routes.priority-events.destination.host=localhost
kete.routes.priority-events.destination.port=5672
kete.routes.priority-events.destination.destination-name=keycloak.high-priority
kete.routes.priority-events.destination.delivery-mode=persistent
kete.routes.priority-events.destination.priority=9
kete.routes.priority-events.destination.time-to-live-seconds=300
```

### Example 7: Non-Persistent High-Throughput

```bash
kete.routes.fast-events.destination.kind=amqp-1
kete.routes.fast-events.realm-matchers.realm=list:master
kete.routes.fast-events.destination.host=localhost
kete.routes.fast-events.destination.port=5672
kete.routes.fast-events.destination.destination-name=keycloak.fast
kete.routes.fast-events.destination.delivery-mode=non-persistent
kete.routes.fast-events.destination.priority=4
```



## Destination Types

### Queues vs Topics

**Queues** (point-to-point):
- One consumer receives each message
- Load balancing across consumers

**Topics** (publish-subscribe):
- Multiple subscribers receive each message
- Fan-out pattern

### Message Persistence

```bash
# Persistent (survives broker restart)
kete.routes.amqp.destination.delivery-mode=persistent

# Non-persistent (faster, not durable)
kete.routes.amqp.destination.delivery-mode=non-persistent
```

### Priority and TTL

```bash
# High priority, expires in 5 minutes
kete.routes.amqp.destination.priority=9
kete.routes.amqp.destination.time-to-live-seconds=300
```



## Common AMQP 1.0 Brokers

| Broker | URL Example | Notes |
|--------|-------------|-------|
| ActiveMQ Artemis | `amqp://localhost:5672` | High-performance, JMS 2.0 |
| Azure Service Bus | `amqps://xxx.servicebus.windows.net:5671` | Managed Azure service |
| Qpid Broker-J | `amqp://localhost:5672` | Full AMQP 1.0 broker |
| Qpid Dispatch Router | `amqp://localhost:5672` | High-performance router |
| Apache Qpid C++ | `amqp://localhost:5672` | C++ based broker |



## Azure Service Bus Configuration

Azure Service Bus is fully supported via the `amqp-1` destination. Service Bus only accepts TLS connections, so `tls.enabled=true` is required (the port then defaults to `5671`, or `443` with `transport-type=amqp-web-sockets`).

### Basic Azure Service Bus Example

```bash
kete.routes.azure-events.destination.kind=amqp-1
kete.routes.azure-events.destination.host=your-namespace.servicebus.windows.net
kete.routes.azure-events.destination.tls.enabled=true
kete.routes.azure-events.destination.username=RootManageSharedAccessKey
kete.routes.azure-events.destination.password=your-shared-access-key
kete.routes.azure-events.destination.destination-name=keycloak-events
```

### WebSocket Transport (for Firewall)

KETE connects to `amqpwss://<host>:443` without a path, and there is no setting for one. This combination has not been tested against a real Service Bus namespace. If it does not connect, use the [azure-servicebus](azure-servicebus.md) destination, which uses Microsoft's own client.

```bash
kete.routes.azure-ws.destination.kind=amqp-1
kete.routes.azure-ws.destination.host=your-namespace.servicebus.windows.net
kete.routes.azure-ws.destination.tls.enabled=true
kete.routes.azure-ws.destination.username=RootManageSharedAccessKey
kete.routes.azure-ws.destination.password=your-shared-access-key
kete.routes.azure-ws.destination.destination-name=keycloak-events
kete.routes.azure-ws.destination.transport-type=amqp-web-sockets
```

### Obtaining Credentials

1. Go to Azure Portal → Service Bus Namespace
2. Navigate to **Shared access policies**
3. Select or create a policy with **Send** permission
4. Use **Policy Name** as `username` and **Primary Key** as `password`



## Quick Starts

| Broker | Quick Start |
|--------|-------------|
| ActiveMQ Artemis | [amqp-1-activemq](https://github.com/FortuneN/kete/tree/release/quick-starts/amqp-1-activemq/) |
| RabbitMQ | [amqp-1-rabbitmq](https://github.com/FortuneN/kete/tree/release/quick-starts/amqp-1-rabbitmq/) |
| Apache Qpid | [amqp-1-qpid](https://github.com/FortuneN/kete/tree/release/quick-starts/amqp-1-qpid/) |
| Azure Event Hubs | [amqp-1-azure-event-hubs](https://github.com/FortuneN/kete/tree/release/quick-starts/amqp-1-azure-event-hubs/) |
| Azure Event Hubs Emulator | [amqp-1-azure-event-hubs-emulator](https://github.com/FortuneN/kete/tree/release/quick-starts/amqp-1-azure-event-hubs-emulator/) |
| Azure Service Bus | [amqp-1-azure-service-bus](https://github.com/FortuneN/kete/tree/release/quick-starts/amqp-1-azure-service-bus/) |
| Azure Service Bus Emulator | [amqp-1-azure-service-bus-emulator](https://github.com/FortuneN/kete/tree/release/quick-starts/amqp-1-azure-service-bus-emulator/) |
| Amazon MQ (ActiveMQ) | [amqp-1-amazon-mq](https://github.com/FortuneN/kete/tree/release/quick-starts/amqp-1-amazon-mq/) |
| Solace PubSub+ | [amqp-1-solace](https://github.com/FortuneN/kete/tree/release/quick-starts/amqp-1-solace/) |



## See Also

- [AMQP 0.9.1 Destination](amqp-0.9.1.md) — RabbitMQ native protocol with exchanges and routing
- [Serializers](../serializers/overview.md)
- [Matchers](../matchers/overview.md)
- [Event Types](../event-types.md)
- [Certificate Loaders](../certificate-loaders/overview.md)
