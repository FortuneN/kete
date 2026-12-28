# Kafka Destination

Stream Keycloak events to Kafka-compatible systems.

| Property | Value |
|----------|-------|
| **`destination.kind`** | `kafka` |
| **Protocol** | Apache Kafka Protocol |




## Compatible Systems

| System | Notes |
|--------|-------|
| **Apache Kafka** | Primary target, all features supported |
| **Redpanda** | Kafka-compatible, zero-JVM |
| **Confluent Cloud** | Managed Kafka (supports SASL/TLS) |
| **Azure Event Hubs** | Kafka protocol endpoint (requires SASL_SSL) |
| **Amazon MSK** | Managed Kafka (SASL/SCRAM or mTLS; IAM authentication is not supported) |
| **Aiven for Kafka** | Multi-cloud managed Kafka |
| **Strimzi** | Kubernetes Kafka operator |
| **WarpStream** | Confluent's zero-disk Kafka |
| **Instaclustr** | Multi-cloud managed Kafka |



## Example Configurations

=== "Apache Kafka"

    ```bash
    kete.routes.kafka.destination.kind=kafka
    kete.routes.kafka.destination.bootstrap.servers=kafka1:9092,kafka2:9092,kafka3:9092
    kete.routes.kafka.destination.topic=keycloak-events
    # Defaults: acks=all, compression=lz4, idempotence=true
    ```

=== "Redpanda"

    ```bash
    kete.routes.redpanda.destination.kind=kafka
    kete.routes.redpanda.destination.bootstrap.servers=redpanda:9092
    kete.routes.redpanda.destination.topic=keycloak-events
    # Same configuration as Kafka - fully compatible
    ```

=== "Confluent Cloud"

    ```bash
    kete.routes.confluent.destination.kind=kafka
    kete.routes.confluent.destination.bootstrap.servers=pkc-xxxxx.region.confluent.cloud:9092
    kete.routes.confluent.destination.topic=keycloak-events
    kete.routes.confluent.destination.security.protocol=SASL_SSL
    kete.routes.confluent.destination.sasl.mechanism=PLAIN
    kete.routes.confluent.destination.sasl.jaas.config=org.apache.kafka.common.security.plain.PlainLoginModule required username="API_KEY" password="API_SECRET";
    ```

=== "Azure Event Hubs"

    ```bash
    kete.routes.eventhubs.destination.kind=kafka
    kete.routes.eventhubs.destination.bootstrap.servers=your-namespace.servicebus.windows.net:9093
    kete.routes.eventhubs.destination.topic=keycloak-events
    kete.routes.eventhubs.destination.security.protocol=SASL_SSL
    kete.routes.eventhubs.destination.sasl.mechanism=PLAIN
    kete.routes.eventhubs.destination.sasl.jaas.config=org.apache.kafka.common.security.plain.PlainLoginModule required username="$ConnectionString" password="Endpoint=sb://...";
    ```

=== "Amazon MSK"

    ```bash
    kete.routes.msk.destination.kind=kafka
    kete.routes.msk.destination.bootstrap.servers=broker1.msk.region.amazonaws.com:9096
    kete.routes.msk.destination.topic=keycloak-events
    kete.routes.msk.destination.security.protocol=SASL_SSL
    kete.routes.msk.destination.sasl.mechanism=SCRAM-SHA-512
    kete.routes.msk.destination.sasl.jaas.config=org.apache.kafka.common.security.scram.ScramLoginModule required username="keycloak" password="secret";
    ```

    MSK IAM authentication (`AWS_MSK_IAM` with `software.amazon.msk.auth.iam.IAMLoginModule`) is not available: the login module is not bundled and cannot be added from outside because the Kafka client is shaded into the KETE jar. Use SASL/SCRAM (port 9096) or mTLS (port 9094). MSK Serverless accepts only IAM authentication, so KETE cannot connect to it.



## Features

- Every record is keyed by the event type (`LOGIN`, `USER_CREATE`, …), giving per-event-type partition affinity
- Cluster reachability is verified at start-up with `AdminClient.describeCluster()` (10 second timeout), and again for every new instance in the pool. While the brokers cannot be reached the route stays off and is tried again in the background
- ✅ Full Kafka producer configuration support
- ✅ Idempotent producer (the Kafka client's own retries create no duplicates; a KETE route retry after a failed send still can)
- ✅ Topic templating with variables
- ✅ Event metadata in message headers
- ✅ SASL and TLS authentication

!!! warning "Transactional Producers Not Supported"
    Transactional producers (`transactional.id`) are not supported due to destination pooling. Use idempotent producers instead, which are enabled by default.



## Configuration Properties

### Required Properties

| Property | Description | Example |
|----------|-------------|---------|
| `bootstrap.servers` | Comma-separated Kafka broker list | `kafka1:9092,kafka2:9092` |
| `topic` | Topic to publish to (supports templating) | `keycloak-events` |

### Optional Properties

Any property under `kete.routes.<NAME>.destination.*` is passed directly to the Kafka producer, except for `topic` which is used internally.

#### Defaults Set by KETE

These properties are explicitly configured by KETE via `putIfAbsent` (can be overridden):

| Property | Default |
|----------|---------|
| `linger.ms` | `5` |
| `batch.size` | `32768` |
| `compression.type` | `lz4` |
| `key.serializer` | StringSerializer |
| `value.serializer` | ByteArraySerializer |

#### Reliability Defaults

When `acks` is **not** configured, KETE sets `acks=all` and `enable.idempotence=true` as a pair. If you set `acks` yourself, `enable.idempotence` is left to the Kafka client default (an explicit `enable.idempotence=true` with `acks=1` would fail producer construction).

Kafka does not allow an idempotent producer together with `retries=0` or with more than 5 `max.in.flight.requests.per.connection`. With one of these KETE sets `enable.idempotence=false`, unless you set it to `true` yourself; then the route does not start.

| Property | Default |
|----------|---------|
| `acks` | `all` (only when not configured) |
| `enable.idempotence` | `true` (only when `acks` is not configured), `false` with `retries=0` or more than 5 requests in flight |
| `max.in.flight.requests.per.connection` | `5` (Kafka client default) |

`sasl.jaas.config` values that reference `org.apache.kafka.*` login modules are rewritten to the shaded class names automatically, so the standard unshaded names can be used. This is done only for `sasl.jaas.config`: in `key.serializer`, `value.serializer` and every other setting that takes a class name, write the shaded name, for example `kete.org.apache.kafka.common.serialization.StringSerializer`.

#### Common Properties

| Property | Description | Default | Example |
|----------|-------------|---------|---------|
| `bootstrap.servers` | Kafka broker addresses (required) | - | `kafka1:9092,kafka2:9092` |
| `topic` | Topic name (required, supports templating) | - | `keycloak-events-${realmLowerCase}` |
| `acks` | Acknowledgment mode | `all` | `all`, `0`, `1` |
| `compression.type` | Compression algorithm | `lz4` | `gzip`, `snappy`, `lz4`, `zstd` |
| `batch.size` | Batch size in bytes | `32768` | `65536` |
| `linger.ms` | Batch linger time | `5` | `10` |
| `buffer.memory` | Producer buffer memory | `33554432` | `67108864` |
| `retries` | Retry attempts | `2147483647` | `3` |
| `max.in.flight.requests.per.connection` | Max unacked requests | `5` | `1` |
| `enable.idempotence` | Idempotent producer (`false` is honoured only when `acks` is also set) | `true` | `true`, `false` |
| `pool.min-idle` | Minimum idle connections in pool | `1` | `5` |
| `pool.max-idle` | Maximum idle connections in pool | `10` | `20` |
| `pool.max-total` | Maximum total instances in the pool — each one is a full `KafkaProducer` with its own I/O thread and up to 32 MiB of buffer, and sends one event at a time. See [Tuning Guidelines](overview.md#tuning-guidelines) | `20` | `4` |

### Topic Templating

The topic name supports variable substitution:

```bash
# Dynamic topic per realm
kete.routes.kafka.destination.topic=keycloak-events-${realmLowerCase}

# Dynamic topic per event type
kete.routes.kafka.destination.topic=keycloak-${eventTypeLowerCase}
```

Available variables: `${realmLowerCase}`, `${realmUpperCase}`, `${realmKebabCase}`, `${realmPascalCase}`, `${realmCamelCase}`, `${eventTypeLowerCase}`, `${eventTypeUpperCase}`, `${eventTypeKebabCase}`, `${eventTypePascalCase}`, `${eventTypeCamelCase}`, `${kindLowerCase}`, `${kindUpperCase}`, `${kindKebabCase}`, `${kindPascalCase}`, `${kindCamelCase}`, `${resourceTypeLowerCase}`, `${resourceTypeUpperCase}`, `${resourceTypeKebabCase}`, `${resourceTypePascalCase}`, `${resourceTypeCamelCase}`, `${operationTypeLowerCase}`, `${operationTypeUpperCase}`, `${operationTypeKebabCase}`, `${operationTypePascalCase}`, `${operationTypeCamelCase}`, `${resultLowerCase}`, `${resultUpperCase}`, `${resultKebabCase}`, `${resultPascalCase}`, `${resultCamelCase}`. The `${resourceType…}` and `${operationType…}` variables have a value only for admin events, see [Variables Without a Value](overview.md#variables-without-a-value)

### Custom Headers

Custom headers can be added to Kafka messages:

```bash
kete.routes.kafka.destination.headers.X-Source=keycloak
kete.routes.kafka.destination.headers.X-Environment=production
```

All custom headers are included in the Kafka message headers, alongside the standard `eventkind`, `eventtype` and `contenttype` headers that are always set. Custom headers with one of these three names are ignored.

### TLS Properties

See [TLS & mTLS](overview.md#tls-mtls) for full details on TLS options. KETE maps the standard `tls.*` properties onto the Kafka producer's `ssl.*` settings; when `tls.enabled=true`, `security.protocol` **must** be set to `SSL` or `SASL_SSL`.

| `tls.*` property | Kafka producer property |
|------------------|-------------------------|
| `tls.enabled=true` | requires `security.protocol=SSL` or `SASL_SSL` |
| `tls.version` | `ssl.protocol` |
| `tls.verify-hostname=true` | `ssl.endpoint.identification.algorithm=https`. This is already the Kafka client's default, so the hostname is also checked without it. To switch the check off, set `ssl.endpoint.identification.algorithm` to an empty value |
| `tls.trust-store.loader.*`, `tls.trust-store.password`, `tls.trust-store.type` | `ssl.truststore.location`, `ssl.truststore.password`, `ssl.truststore.type` |
| `tls.trust-store.trust-manager-algorithm` | `ssl.trustmanager.algorithm` |
| `tls.key-store.loader.*`, `tls.key-store.password`, `tls.key-store.type` | `ssl.keystore.location`, `ssl.keystore.password`, `ssl.keystore.type` |
| `tls.key-store.key-password` | `ssl.key.password` |
| `tls.key-store.key-manager-algorithm` | `ssl.keymanager.algorithm` |

The raw `ssl.*` producer properties can also be set directly (see the security example below).

## Configuration Examples

### Example 1: Multiple Topics by Event Type

```bash
# Login events to one topic (glob)
kete.routes.logins.destination.kind=kafka
kete.routes.logins.realm-matchers.realm=list:master
kete.routes.logins.event-matchers.login=glob:LOGIN*
kete.routes.logins.destination.bootstrap.servers=kafka:9092
kete.routes.logins.destination.topic=keycloak-logins

# Changes to users to another topic (admin event format: RESOURCETYPE_OPERATIONTYPE).
# This also matches a few user events, such as USER_INFO_REQUEST
kete.routes.admin.destination.kind=kafka
kete.routes.admin.realm-matchers.realm=list:master
kete.routes.admin.event-matchers.user-ops=glob:USER_*
kete.routes.admin.destination.bootstrap.servers=kafka:9092
kete.routes.admin.destination.topic=keycloak-admin
```

### Example 2: Multi-Cluster Setup

```bash
# Primary cluster
kete.routes.primary.destination.kind=kafka
kete.routes.primary.realm-matchers.realm=list:master
kete.routes.primary.event-matchers.filter=glob:*
kete.routes.primary.destination.bootstrap.servers=kafka-primary:9092
kete.routes.primary.destination.topic=events

# Backup cluster
kete.routes.backup.destination.kind=kafka
kete.routes.backup.realm-matchers.realm=list:master
kete.routes.backup.event-matchers.filter=glob:*
kete.routes.backup.destination.bootstrap.servers=kafka-backup:9092
kete.routes.backup.destination.topic=events
```

### Example 3: Per-Realm Topics

```bash
# Production realm
kete.routes.prod-example.destination.kind=kafka
kete.routes.prod-example.realm-matchers.realm=list:production
kete.routes.prod-example.event-matchers.filter=glob:*
kete.routes.prod-example.destination.bootstrap.servers=kafka:9092
kete.routes.prod-example.destination.topic=prod-events

# Development realm
kete.routes.dev-example.destination.kind=kafka
kete.routes.dev-example.realm-matchers.realm=list:development
kete.routes.dev-example.event-matchers.filter=glob:*
kete.routes.dev-example.destination.bootstrap.servers=kafka:9092
kete.routes.dev-example.destination.topic=dev-events
```

### Example 4: Production Configuration (High Reliability)

```bash
kete.routes.prod.destination.kind=kafka
kete.routes.prod.destination.bootstrap.servers=kafka1:9092,kafka2:9092,kafka3:9092
kete.routes.prod.destination.topic=keycloak-events
kete.routes.prod.destination.acks=all
kete.routes.prod.destination.compression.type=snappy
kete.routes.prod.destination.enable.idempotence=true
kete.routes.prod.destination.max.in.flight.requests.per.connection=5
kete.routes.prod.destination.retries=10
```

### Example 5: High Throughput Configuration

```bash
kete.routes.throughput.destination.kind=kafka
kete.routes.throughput.destination.bootstrap.servers=kafka:9092
kete.routes.throughput.destination.topic=keycloak-events
kete.routes.throughput.destination.acks=1
kete.routes.throughput.destination.compression.type=lz4
kete.routes.throughput.destination.batch.size=65536
kete.routes.throughput.destination.linger.ms=10
kete.routes.throughput.destination.buffer.memory=67108864
```

### Example 6: Low Latency Configuration

```bash
kete.routes.lowlatency.destination.kind=kafka
kete.routes.lowlatency.destination.bootstrap.servers=kafka:9092
kete.routes.lowlatency.destination.topic=keycloak-events
kete.routes.lowlatency.destination.acks=1
kete.routes.lowlatency.destination.linger.ms=0
kete.routes.lowlatency.destination.compression.type=none
```

### Example 7: Security Configuration (TLS/SASL)

```bash
kete.routes.secure.destination.kind=kafka
kete.routes.secure.destination.bootstrap.servers=kafka-secure:9093
kete.routes.secure.destination.topic=keycloak-events
kete.routes.secure.destination.security.protocol=SASL_SSL
kete.routes.secure.destination.sasl.mechanism=SCRAM-SHA-512
kete.routes.secure.destination.sasl.jaas.config=org.apache.kafka.common.security.scram.ScramLoginModule required username="keycloak" password="secret";
kete.routes.secure.destination.ssl.truststore.location=/path/to/truststore.jks
kete.routes.secure.destination.ssl.truststore.password=truststore-password
```



## Quick Starts

| Broker | Quick Start |
|--------|-------------|
| Apache Kafka | [kafka-apache](https://github.com/FortuneN/kete/tree/release/quick-starts/kafka-apache/) |
| Redpanda | [kafka-redpanda](https://github.com/FortuneN/kete/tree/release/quick-starts/kafka-redpanda/) |
| Confluent Cloud | [kafka-confluent](https://github.com/FortuneN/kete/tree/release/quick-starts/kafka-confluent/) |
| Azure Event Hubs | [kafka-azure-event-hubs](https://github.com/FortuneN/kete/tree/release/quick-starts/kafka-azure-event-hubs/) |
| Azure Event Hubs Emulator | [kafka-azure-event-hubs-emulator](https://github.com/FortuneN/kete/tree/release/quick-starts/kafka-azure-event-hubs-emulator/) |
| Amazon MSK | [kafka-amazon-msk](https://github.com/FortuneN/kete/tree/release/quick-starts/kafka-amazon-msk/) |



## See Also

- [Serializers](../serializers/overview.md)
- [Matchers](../matchers/overview.md)
- [Event Types](../event-types.md)
- [Certificate Loaders](../certificate-loaders/overview.md)
