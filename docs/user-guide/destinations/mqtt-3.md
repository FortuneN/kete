# MQTT 3 Destination

Stream Keycloak events to MQTT 3 brokers.

| Property | Value |
|----------|-------|
| **`destination.kind`** | `mqtt-3` |
| **Protocol** | MQTT 3.1.1 |



## Compatible Systems

| System | Notes |
|--------|-------|
| **Eclipse Mosquitto** | Most popular open-source broker |
| **HiveMQ** | Enterprise MQTT, clustering |
| **HiveMQ Cloud** | Managed HiveMQ service |
| **EMQX** | High-performance, clustering |
| **EMQX Cloud** | Managed EMQX service |
| **NanoMQ** | Ultra-lightweight, IoT edge |
| **VerneMQ** | Distributed, Erlang-based |
| **RabbitMQ** | Via `rabbitmq_mqtt` plugin |
| **ActiveMQ Artemis** | Multi-protocol broker |
| **Azure Event Grid** | MQTT Broker feature |
| **Solace PubSub+** | Native MQTT support |
| **Apache RocketMQ** | Via [rocketmq-mqtt](https://github.com/apache/rocketmq-mqtt) gateway |
| **AWS IoT Core** | Managed, auto-scaling |
| **Azure IoT Hub** | Managed, device management |



## Example Configurations

=== "Mosquitto"

    ```bash
    kete.routes.mosquitto.destination.kind=mqtt-3
    kete.routes.mosquitto.destination.host=mosquitto.example.com
    kete.routes.mosquitto.destination.port=1883
    kete.routes.mosquitto.destination.topic=keycloak/events
    kete.routes.mosquitto.destination.qos=1
    kete.routes.mosquitto.destination.username=keycloak
    kete.routes.mosquitto.destination.password=secret
    ```

=== "AWS IoT Core"

    ```bash
    kete.routes.awsiot.destination.kind=mqtt-3
    kete.routes.awsiot.destination.host=your-endpoint.iot.region.amazonaws.com
    kete.routes.awsiot.destination.port=8883
    kete.routes.awsiot.destination.topic=keycloak/events
    kete.routes.awsiot.destination.qos=1
    kete.routes.awsiot.destination.tls.enabled=true
    kete.routes.awsiot.destination.tls.key-store.loader.kind=pkcs12-file-path
    kete.routes.awsiot.destination.tls.key-store.loader.path=/certs/device.p12
    kete.routes.awsiot.destination.tls.key-store.password=keystorepass
    ```

=== "Azure IoT Hub"

    ```bash
    kete.routes.azureiot.destination.kind=mqtt-3
    kete.routes.azureiot.destination.host=your-hub.azure-devices.net
    kete.routes.azureiot.destination.port=8883
    kete.routes.azureiot.destination.topic=devices/keycloak/messages/events/
    kete.routes.azureiot.destination.qos=1
    kete.routes.azureiot.destination.tls.enabled=true
    kete.routes.azureiot.destination.username=your-hub.azure-devices.net/keycloak
    kete.routes.azureiot.destination.password=SharedAccessSignature...
    ```

    IoT Hub requires the MQTT client ID to be the device ID. KETE connects as `<client-id-prefix>-<n>` and counts `n` up with every new connection, and a fixed client ID cannot be set. This combination has not been tested against a real IoT Hub; [Azure Event Hubs](azure-eventhubs.md) is the tested way to get events into Azure.

=== "HiveMQ Cloud"

    ```bash
    kete.routes.hivemq.destination.kind=mqtt-3
    kete.routes.hivemq.destination.host=xxxxx.s1.eu.hivemq.cloud
    kete.routes.hivemq.destination.port=8883
    kete.routes.hivemq.destination.topic=keycloak/events
    kete.routes.hivemq.destination.qos=1
    kete.routes.hivemq.destination.tls.enabled=true
    kete.routes.hivemq.destination.username=your-username
    kete.routes.hivemq.destination.password=your-password
    ```



## Features

- Configurable QoS levels (0, 1, 2)
- TLS/SSL support with mutual TLS (mTLS)
- Automatic reconnection
- Clean session support
- Username/password authentication

**Limitation:** MQTT 3.1.1 does not support message headers. Event metadata (event type, admin flag) is not transmitted with messages. For header support, use [MQTT 5](mqtt-5.md).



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
kete.routes.mqtt.destination.topic=keycloak/${realmLowerCase}/events

# Dynamic topic per event type
kete.routes.mqtt.destination.topic=keycloak/events/${eventTypeLowerCase}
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
| `clean-session` | `true` | Start with clean session. `false` brings no benefit: every new connection has a new client ID, so no session is ever continued, and the broker keeps the old ones until they expire | `false` |
| `connection-timeout-seconds` | `10` | Timeout in seconds for each step of connecting: opening the connection, the TLS handshake and the broker's answer. A broker that never answers is given up after three times this value; `0` waits without a limit | `60` |
| `keep-alive-interval-seconds` | `60` | Keep-alive ping interval in seconds, at most 65535 | `120` |
| `max-inflight` | `2048` | Maximum number of in-flight messages (QoS 1/2), at least 1. No practical effect, because each connection sends one event at a time | `4096` |
| `username` | `""` | MQTT username | `admin` |
| `password` | `""` | MQTT password | `secret123` |
| `pool.min-idle` | `1` | Minimum idle connections in pool | `5` |
| `pool.max-idle` | `10` | Maximum idle connections in pool | `20` |
| `pool.max-total` | `20` | Maximum total connections in pool | `50` |

!!! note "No Message Headers"
    MQTT 3.1.1 does not support message headers (this is a protocol limitation); `destination.headers.*` entries are ignored. For header support, use [MQTT 5](mqtt-5.md).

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

### Basic MQTT

```bash
kete.routes.mqtt.destination.kind=mqtt-3
kete.routes.mqtt.realm-matchers.realm=list:master
kete.routes.mqtt.destination.host=mosquitto.local
kete.routes.mqtt.destination.port=1883
kete.routes.mqtt.destination.topic=keycloak/events
kete.routes.mqtt.destination.qos=1
```

### Secure MQTT with TLS

```bash
kete.routes.secure-mqtt.destination.kind=mqtt-3
kete.routes.secure-mqtt.realm-matchers.realm=list:master
kete.routes.secure-mqtt.destination.host=mqtt.example.com
kete.routes.secure-mqtt.destination.port=8883
kete.routes.secure-mqtt.destination.topic=keycloak/events
kete.routes.secure-mqtt.destination.tls.enabled=true
kete.routes.secure-mqtt.destination.username=keycloak
kete.routes.secure-mqtt.destination.password=secret
```

### MQTT with mTLS

```bash
kete.routes.mtls-mqtt.destination.kind=mqtt-3
kete.routes.mtls-mqtt.destination.host=secure-broker.example.com
kete.routes.mtls-mqtt.destination.port=8883
kete.routes.mtls-mqtt.destination.topic=keycloak/events
kete.routes.mtls-mqtt.destination.tls.enabled=true
kete.routes.mtls-mqtt.destination.tls.key-store.loader.kind=pkcs12-file-path
kete.routes.mtls-mqtt.destination.tls.key-store.loader.path=/certs/client.p12
kete.routes.mtls-mqtt.destination.tls.key-store.password=keystorepass
kete.routes.mtls-mqtt.destination.tls.trust-store.loader.kind=jks-file-path
kete.routes.mtls-mqtt.destination.tls.trust-store.loader.path=/certs/truststore.jks
kete.routes.mtls-mqtt.destination.tls.trust-store.password=truststorepass
```



## Quick Starts

| Broker | Quick Start |
|--------|-------------|
| Eclipse Mosquitto | [mqtt-3-mosquitto](https://github.com/FortuneN/kete/tree/release/quick-starts/mqtt-3-mosquitto/) |
| EMQX | [mqtt-3-emqx](https://github.com/FortuneN/kete/tree/release/quick-starts/mqtt-3-emqx/) |
| HiveMQ | [mqtt-3-hivemq](https://github.com/FortuneN/kete/tree/release/quick-starts/mqtt-3-hivemq/) |
| VerneMQ | [mqtt-3-vernemq](https://github.com/FortuneN/kete/tree/release/quick-starts/mqtt-3-vernemq/) |
| NanoMQ | [mqtt-3-nanomq](https://github.com/FortuneN/kete/tree/release/quick-starts/mqtt-3-nanomq/) |
| RabbitMQ | [mqtt-3-rabbitmq](https://github.com/FortuneN/kete/tree/release/quick-starts/mqtt-3-rabbitmq/) |
| ActiveMQ Artemis | [mqtt-3-activemq-artemis](https://github.com/FortuneN/kete/tree/release/quick-starts/mqtt-3-activemq-artemis/) |
| Solace PubSub+ | [mqtt-3-solace](https://github.com/FortuneN/kete/tree/release/quick-starts/mqtt-3-solace/) |



## See Also

- [MQTT 5 Destination](mqtt-5.md) — MQTT 5.0 with enhanced features
- [Serializers](../serializers/overview.md)
- [Matchers](../matchers/overview.md)
- [Event Types](../event-types.md)
- [Certificate Loaders](../certificate-loaders/overview.md)
