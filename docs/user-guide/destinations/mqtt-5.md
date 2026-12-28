# MQTT 5 Destination

Stream Keycloak events to MQTT 5 brokers.

| Property | Value |
|----------|-------|
| **`destination.kind`** | `mqtt-5` |
| **Protocol** | MQTT 5 |



## Compatible Systems

| System | Notes |
|--------|-------|
| **HiveMQ** | Full MQTT 5 support, enterprise features |
| **HiveMQ Cloud** | Managed HiveMQ service |
| **EMQX** | High-performance, full MQTT 5 |
| **EMQX Cloud** | Managed EMQX service |
| **NanoMQ** | Ultra-lightweight, full MQTT 5 |
| **Eclipse Mosquitto 1.6+** | Open-source, MQTT 5 since v1.6 |
| **VerneMQ** | Distributed, full MQTT 5 |
| **RabbitMQ** | Via `rabbitmq_mqtt` plugin (3.13+) |
| **ActiveMQ Artemis** | Multi-protocol broker (v2.21+) |
| **Azure Event Grid** | MQTT Broker feature, full MQTT 5 |
| **Solace PubSub+** | Native MQTT 5 support |
| **AWS IoT Core** | Managed |

Not all brokers support MQTT 5. Azure IoT Hub and older Mosquitto versions only support MQTT 3. For broader compatibility, see [mqtt-3](mqtt-3.md).



## MQTT 5 Features

MQTT 5 adds features not available in MQTT 3:

| Feature | Description |
|---------|-------------|
| **User Properties** | Custom key-value headers on messages |
| **Message Expiry** | TTL for messages |
| **Topic Aliases** | Reduce bandwidth for repeated topics |
| **Shared Subscriptions** | Load balancing across subscribers |
| **Request/Response** | Correlation and response topics |
| **Reason Codes** | Detailed error information |

Of these, KETE itself uses user properties (for the event headers) and the content type.



## Example Configurations

=== "HiveMQ"

    ```bash
    kete.routes.hivemq.destination.kind=mqtt-5
    kete.routes.hivemq.destination.host=hivemq.example.com
    kete.routes.hivemq.destination.port=8883
    kete.routes.hivemq.destination.topic=keycloak/events
    kete.routes.hivemq.destination.qos=1
    kete.routes.hivemq.destination.tls.enabled=true
    kete.routes.hivemq.destination.username=keycloak
    kete.routes.hivemq.destination.password=secret
    ```

=== "EMQX"

    ```bash
    kete.routes.emqx.destination.kind=mqtt-5
    kete.routes.emqx.destination.host=emqx.example.com
    kete.routes.emqx.destination.port=8883
    kete.routes.emqx.destination.topic=keycloak/events
    kete.routes.emqx.destination.qos=1
    kete.routes.emqx.destination.tls.enabled=true
    kete.routes.emqx.destination.username=keycloak
    kete.routes.emqx.destination.password=secret
    ```

=== "Mosquitto 1.6+"

    ```bash
    kete.routes.mosquitto5.destination.kind=mqtt-5
    kete.routes.mosquitto5.destination.host=mosquitto.example.com
    kete.routes.mosquitto5.destination.port=1883
    kete.routes.mosquitto5.destination.topic=keycloak/events
    kete.routes.mosquitto5.destination.qos=1
    kete.routes.mosquitto5.destination.username=keycloak
    kete.routes.mosquitto5.destination.password=secret
    ```

=== "VerneMQ"

    ```bash
    kete.routes.vernemq.destination.kind=mqtt-5
    kete.routes.vernemq.destination.host=vernemq.example.com
    kete.routes.vernemq.destination.port=8883
    kete.routes.vernemq.destination.topic=keycloak/events
    kete.routes.vernemq.destination.qos=1
    kete.routes.vernemq.destination.tls.enabled=true
    ```

=== "Azure Event Grid"

    ```bash
    kete.routes.eventgrid.destination.kind=mqtt-5
    kete.routes.eventgrid.destination.host=my-namespace.westus2-1.ts.eventgrid.azure.net
    kete.routes.eventgrid.destination.port=8883
    # the authentication name of the client registered in Event Grid
    kete.routes.eventgrid.destination.username=keycloak-client
    kete.routes.eventgrid.destination.topic=keycloak/events
    kete.routes.eventgrid.destination.qos=1
    kete.routes.eventgrid.destination.tls.enabled=true
    kete.routes.eventgrid.destination.tls.key-store.loader.kind=pem-file-path
    kete.routes.eventgrid.destination.tls.key-store.loader.path=/certs/client.pem
    ```



## Features

- All MQTT 3 features plus:
- User properties (custom headers)
- Configurable QoS levels (0, 1, 2)
- TLS/SSL support with mutual TLS (mTLS)
- Automatic reconnection
- Clean start



## Configuration Properties

### Required Properties

| Property | Description | Example |
|----------|-------------|---------|
| `host` | MQTT broker hostname | `mqtt.example.com` |
| `topic` | MQTT topic to publish to (supports templating) | `keycloak/${realmLowerCase}/events` |

### Dynamic Topics (Templating)

The `topic` property supports template variables:

```bash
# Dynamic topic per realm
kete.routes.mqtt5.destination.topic=keycloak/${realmLowerCase}/events

# Dynamic topic per event type
kete.routes.mqtt5.destination.topic=keycloak/events/${eventTypeLowerCase}
```

Available variables: `${realmLowerCase}`, `${realmUpperCase}`, `${realmKebabCase}`, `${realmPascalCase}`, `${realmCamelCase}`, `${eventTypeLowerCase}`, `${eventTypeUpperCase}`, `${eventTypeKebabCase}`, `${eventTypePascalCase}`, `${eventTypeCamelCase}`, `${kindLowerCase}`, `${kindUpperCase}`, `${kindKebabCase}`, `${kindPascalCase}`, `${kindCamelCase}`, `${resourceTypeLowerCase}`, `${resourceTypeUpperCase}`, `${resourceTypeKebabCase}`, `${resourceTypePascalCase}`, `${resourceTypeCamelCase}`, `${operationTypeLowerCase}`, `${operationTypeUpperCase}`, `${operationTypeKebabCase}`, `${operationTypePascalCase}`, `${operationTypeCamelCase}`, `${resultLowerCase}`, `${resultUpperCase}`, `${resultKebabCase}`, `${resultPascalCase}`, `${resultCamelCase}`. The `${resourceType…}` and `${operationType…}` variables have a value only for admin events, see [Variables Without a Value](overview.md#variables-without-a-value)

### Optional Properties

| Property | Default | Description | Example |
|----------|---------|-------------|---------|
| `port` | `1883` (TCP) / `8883` (TLS) | MQTT broker port | `8883` |
| `transport-type` | `tcp` | Transport: `tcp` or `websocket` | `websocket` |
| `qos` | `1` | Quality of Service (0, 1, or 2) | `2` |
| `retained` | `false` | Retain message on broker | `true` |
| `client-id-prefix` | `kete-<UUID>` | Client ID prefix; each pooled connection uses `<prefix>-<n>` as its client ID. When you set it, use a different prefix for every route and every Keycloak node: a broker closes the older of two connections with the same client ID | `keycloak` |
| `clean-session` | `true` | Clean start (MQTT 5 term). `false` brings no benefit: every new connection has a new client ID, so no session is ever continued | `false` |
| `connection-timeout-seconds` | `10` | Timeout in seconds for each step of connecting: opening the connection, the TLS handshake and the broker's answer. A broker that never answers is given up after three times this value; `0` waits without a limit | `60` |
| `keep-alive-interval-seconds` | `60` | Keep-alive ping interval in seconds, at most 65535 | `120` |
| `max-inflight` | `2048` | Receive Maximum announced to the broker, 1–65535. It limits messages from the broker to KETE only; how many events KETE may have in flight is decided by the broker | `4096` |
| `username` | `""` | MQTT username | `admin` |
| `password` | `""` | MQTT password | `secret123` |
| `pool.min-idle` | `1` | Minimum idle connections in pool | `5` |
| `pool.max-idle` | `10` | Maximum idle connections in pool | `20` |
| `pool.max-total` | `20` | Maximum total connections in pool | `50` |

### Custom Headers (User Properties)

MQTT 5 supports custom headers via User Properties:

```bash
kete.routes.mqtt.destination.headers.X-Source=keycloak
kete.routes.mqtt.destination.headers.X-Environment=production
```

These are included as MQTT 5 User Properties in the message, alongside the standard `eventkind` and `eventtype` User Properties that are always set; the content type is sent as the native MQTT 5 `Content Type` property. Custom headers named `eventkind`, `eventtype` or `contenttype` are ignored.

### TLS Properties

See [TLS & mTLS](overview.md#tls-mtls) for full details on TLS options.

| Property | Default | Description |
|----------|---------|-------------|
| `tls.enabled` | `false` | Enable TLS (`ssl://`; the default port becomes `8883` when enabled) |
| `tls.verify-hostname` | `false` | Verify the broker's hostname against its certificate |
| `tls.key-store.*` | - | Client certificate for mTLS |
| `tls.trust-store.*` | - | CA certificates |



## QoS Levels

| QoS | Name | Description | Use Case |
|-----|------|-------------|----------|
| 0 | At most once | Fire and forget, no acknowledgment | Non-critical events, high throughput |
| 1 | At least once | The broker confirms every event, possible duplicates | Standard event streaming |
| 2 | Exactly once | The broker takes over every event exactly once per publish | Critical audit events |

!!! note "The QoS covers one publish, not the event"
    When a publish fails, the route's [retry](../retry.md) publishes the event again, which can create a duplicate with QoS 2 as well. After the last attempt the event is dropped.

!!! note "In-memory persistence"
    In-flight QoS 1/2 state is kept in memory (`MemoryPersistence`). Delivery guarantees hold for a live client session; messages in flight when the Keycloak process stops are not redelivered.



## Transport Types

| Transport | TLS | Default Port | Scheme |
|-----------|-----|--------------|--------|
| `tcp` | No | 1883 | `tcp://` |
| `tcp` | Yes | 8883 | `ssl://` |
| `websocket` | No | 8000 | `ws://` |
| `websocket` | Yes | 443 | `wss://` |

TLS is controlled by `tls.enabled`, not by the transport type. The correct scheme and port are determined automatically. The WebSocket path is always `/mqtt` and cannot be changed.



## Configuration Examples

### Basic MQTT 5

```bash
kete.routes.mqtt5.destination.kind=mqtt-5
kete.routes.mqtt5.realm-matchers.realm=list:master
kete.routes.mqtt5.destination.host=hivemq.example.com
kete.routes.mqtt5.destination.port=1883
kete.routes.mqtt5.destination.topic=keycloak/events
kete.routes.mqtt5.destination.qos=1
```

### Secure MQTT 5.0 with TLS

```bash
kete.routes.secure-mqtt5.destination.kind=mqtt-5
kete.routes.secure-mqtt5.realm-matchers.realm=list:master
kete.routes.secure-mqtt5.destination.host=mqtt.example.com
kete.routes.secure-mqtt5.destination.port=8883
kete.routes.secure-mqtt5.destination.topic=keycloak/events
kete.routes.secure-mqtt5.destination.tls.enabled=true
kete.routes.secure-mqtt5.destination.username=keycloak
kete.routes.secure-mqtt5.destination.password=secret
```

### MQTT 5 with mTLS

```bash
kete.routes.mtls-mqtt5.destination.kind=mqtt-5
kete.routes.mtls-mqtt5.destination.host=secure-broker.example.com
kete.routes.mtls-mqtt5.destination.port=8883
kete.routes.mtls-mqtt5.destination.topic=keycloak/events
kete.routes.mtls-mqtt5.destination.tls.enabled=true
kete.routes.mtls-mqtt5.destination.tls.key-store.loader.kind=pkcs12-file-path
kete.routes.mtls-mqtt5.destination.tls.key-store.loader.path=/certs/client.p12
kete.routes.mtls-mqtt5.destination.tls.key-store.password=keystorepass
kete.routes.mtls-mqtt5.destination.tls.trust-store.loader.kind=jks-file-path
kete.routes.mtls-mqtt5.destination.tls.trust-store.loader.path=/certs/truststore.jks
kete.routes.mtls-mqtt5.destination.tls.trust-store.password=truststorepass
```



## Quick Starts

| Broker | Quick Start |
|--------|-------------|
| Eclipse Mosquitto | [mqtt-5-mosquitto](https://github.com/FortuneN/kete/tree/release/quick-starts/mqtt-5-mosquitto/) |
| EMQX | [mqtt-5-emqx](https://github.com/FortuneN/kete/tree/release/quick-starts/mqtt-5-emqx/) |
| HiveMQ | [mqtt-5-hivemq](https://github.com/FortuneN/kete/tree/release/quick-starts/mqtt-5-hivemq/) |
| VerneMQ | [mqtt-5-vernemq](https://github.com/FortuneN/kete/tree/release/quick-starts/mqtt-5-vernemq/) |
| NanoMQ | [mqtt-5-nanomq](https://github.com/FortuneN/kete/tree/release/quick-starts/mqtt-5-nanomq/) |
| RabbitMQ | [mqtt-5-rabbitmq](https://github.com/FortuneN/kete/tree/release/quick-starts/mqtt-5-rabbitmq/) |
| ActiveMQ Artemis | [mqtt-5-activemq-artemis](https://github.com/FortuneN/kete/tree/release/quick-starts/mqtt-5-activemq-artemis/) |
| Azure Event Grid | [mqtt-5-azure-event-grid](https://github.com/FortuneN/kete/tree/release/quick-starts/mqtt-5-azure-event-grid/) |
| Solace PubSub+ | [mqtt-5-solace](https://github.com/FortuneN/kete/tree/release/quick-starts/mqtt-5-solace/) |



## See Also

- [MQTT 3 Destination](mqtt-3.md) — MQTT 3.1.1 for broader compatibility
- [Serializers](../serializers/overview.md)
- [Matchers](../matchers/overview.md)
- [Event Types](../event-types.md)
- [Certificate Loaders](../certificate-loaders/overview.md)
