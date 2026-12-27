# Third-Party Libraries

Complete list of dependencies used by KETE, with versions and purposes.

---

##  CRITICAL: Dependency Shading Requirement

**ALL runtime dependencies (non-`provided`, non-`test` scope) MUST be shade-relocated.**

### Why Shading is Mandatory

Keycloak is a large application with many internal dependencies. Different Keycloak versions bundle different versions of common libraries:

- **Guava**: Version varies across Keycloak releases → `NoSuchMethodError` at runtime
- **Jackson**: The version differs between Keycloak releases (2.17.x in Keycloak 25) and from KETE's own → Method signature mismatches
- **Netty**: Used by the Redis, Pulsar, AWS and Azure clients and by Keycloak → Class loading conflicts
- **Apache Commons**: Multiple libraries (lang3, text, pool2, io) with version mismatches
- **BouncyCastle**: Newer Keycloak versions have post-quantum crypto incompatibility with older BC versions

### What Happens Without Shading

```
java.lang.NoSuchMethodError: com.google.common.base.Preconditions.checkArgument(...)
java.lang.ClassNotFoundException: org.apache.commons.pool2.impl.GenericObjectPoolConfig
java.lang.NoClassDefFoundError: org/bouncycastle/asn1/misc/MiscObjectIdentifiers
```

### How Shading Solves This

Maven Shade Plugin relocates all our dependencies under `kete.*`:

```
Original:  com.google.common.base.Preconditions
Relocated: kete.com.google.common.base.Preconditions
```

Result: **Zero classpath conflicts** - Our libraries are completely isolated from Keycloak's.

### Multi-Version Keycloak Compatibility

- Extension compiles against: **Keycloak 25.0.6** (minimum supported)
- Extension tested with: **Keycloak 26.0.0** (end-to-end tests in CI) and **26.0.7** (quick-start image). Dependency updates are also run against ten versions from **25.0.6** to **26.8.4**, with the full test suite and all local quick-starts on each
- Shading enables: **Same JAR works on all of them** without recompilation

### Implementation

See `pom.xml` → `maven-shade-plugin` → `<relocations>` section. Every runtime dependency has a corresponding relocation entry, with the one exception below.

**DO NOT** add new runtime dependencies without adding a matching `<relocation>` entry.

**The one exception:** `com.github.luben.zstd` and `org.xerial.snappy` (Kafka's `zstd` and `snappy` compression) keep their original names. Their native libraries look the Java classes up by name, so a relocated copy fails with `UnsatisfiedLinkError`. Keycloak ships neither library, and `run-jar-check.ps1` allows exactly these two.

---

## Runtime Dependencies

### Messaging & Streaming

| Library | Version | Purpose |
|---------|---------|---------|
| `kafka-clients` | 4.3.2 | Apache Kafka producer |
| `amqp-client` | 5.39.0 | RabbitMQ AMQP 0-9-1 client |
| `org.eclipse.paho.client.mqttv3` | 1.2.5 | MQTT 3.1.1 client |
| `org.eclipse.paho.mqttv5.client` | 1.2.5 | MQTT 5.0 client |
| `qpid-jms-client` | 2.11.0 (with `proton-j` 0.35.0, shared with the Azure AMQP clients) | AMQP 1.0 JMS client |
| `pooled-jms` | 3.2.6 | Declared, but not used by KETE's own code (pooling is done with `commons-pool2`) |
| `pulsar-client` | 4.0.15 | Apache Pulsar producer |
| `lettuce-core` | 6.8.2.RELEASE | Redis Pub/Sub and Streams client |
| `postgresql` | 42.7.15 | PostgreSQL JDBC driver (LISTEN/NOTIFY and PGMQ) |
| `mssql-jdbc` | 13.6.3.jre11 | Microsoft JDBC driver for SQL Server (Service Broker) |
| `jnats` | 2.27.0 | NATS and JetStream client (its `bcprov-lts8on` is excluded; Ed25519 signing uses `bcprov-jdk18on`) |
| `activemq-stomp` | 6.4.1 | STOMP protocol client |
| `activemq-client` | 6.4.1 | Needed by `activemq-stomp` |
| `jeromq` | 0.6.0 | ZeroMQ (pure Java) |
| `Java-WebSocket` | 1.6.0 | WebSocket client |
| `signalr` | 11.0.1 | ASP.NET SignalR hub client |
| `socket.io-client` | 2.1.2 | Socket.IO protocol client |

### AWS SDK

| Library | Version | Purpose |
|---------|---------|---------|
| `sqs` | 2.61.6 | Amazon SQS client |
| `sns` | 2.61.6 | Amazon SNS client |
| `kinesis` | 2.61.6 | Amazon Kinesis client |
| `eventbridge` | 2.61.6 | Amazon EventBridge client |
| `sts` | 2.61.6 | AWS STS (assume role) |
| `url-connection-client` | 2.61.6 | HTTP transport for AWS SDK |

### Azure SDK

| Library | Version | Purpose |
|---------|---------|---------|
| `azure-storage-queue` | 12.30.2 | Azure Storage Queue client |
| `azure-messaging-webpubsub` | 1.6.1 | Azure Web PubSub client |
| `azure-messaging-eventhubs` | 5.22.1 | Azure Event Hubs client |
| `azure-messaging-servicebus` | 7.19.1 | Azure Service Bus client |
| `azure-messaging-eventgrid` | 4.32.1 | Azure Event Grid client |
| `azure-identity` | 1.19.0 | Managed Identity / Default Azure Credential |
| `azure-core-http-netty` | 1.17.0 | Netty HTTP transport for Azure SDK |

### Google Cloud SDK

| Library | Version | Purpose |
|---------|---------|---------|
| `google-api-services-pubsub` | v1-rev20250414-2.0.0 | GCP Pub/Sub REST client |
| `grpc-google-cloud-tasks-v2` | 2.106.0 | GCP Cloud Tasks gRPC stubs |
| `google-auth-library-oauth2-http` | 1.61.0 (managed via `google-auth-library-bom`) | Google OAuth2 credentials |

### Serialization (Jackson)

| Library | Version | Purpose |
|---------|---------|---------|
| `jackson-databind` | 2.23.1 | JSON serialization |
| `jackson-dataformat-xml` | 2.23.1 | XML serialization |
| `jackson-dataformat-yaml` | 2.23.1 | YAML serialization |
| `jackson-dataformat-csv` | 2.23.1 | CSV serialization |
| `jackson-dataformat-toml` | 2.23.1 | TOML serialization |
| `jackson-dataformat-smile` | 2.23.1 | Smile (binary JSON) serialization |
| `jackson-dataformat-cbor` | 2.23.1 | CBOR (binary) serialization |
| `jackson-dataformat-properties` | 2.23.1 | Java Properties serialization |

### Serialization (Avro & Protobuf)

| Library | Version | Purpose |
|---------|---------|---------|
| `avro` | 1.12.2 | Avro serializer (schema-based, `GenericRecord`) |
| `protobuf-java` | 4.37.1 (managed; at least the 4.33.6 the Cloud Tasks stubs are generated for) | Protobuf serializer (`DynamicMessage` from the bundled descriptor set) |

### gRPC

| Library | Version | Purpose |
|---------|---------|---------|
| `grpc-okhttp`, `grpc-auth` (declared) | 1.86.0 (managed via `grpc-bom`) | gRPC OkHttp transport and auth for the gRPC and GCP Cloud Tasks destinations |
| `grpc-api`, `grpc-core`, `grpc-stub`, `grpc-context`, `grpc-util`, `grpc-protobuf`, `grpc-protobuf-lite` (transitive) | 1.86.0 (managed via `grpc-bom`) | gRPC runtime pulled in by the declared gRPC artifacts and the Cloud Tasks stubs |

### HTTP, OAuth & Resilience

| Library | Version | Purpose |
|---------|---------|---------|
| `resilience4j-retry` | 2.4.0 | Retry with configurable wait duration |
| `oauth2-oidc-sdk` | 11.39.1 (with `nimbus-jose-jwt` 10.11.1) | OAuth 2.0 Client Credentials |

### Utilities

| Library | Version | Purpose |
|---------|---------|---------|
| `commons-lang3` | 3.22.0 | String utilities |
| `commons-io` | 2.22.0 | Not used by KETE's own code |
| `commons-text` | 1.15.0 | Template interpolation (StringSubstitutor) |
| `commons-configuration2` | 2.15.1 | Configuration parsing |
| `commons-pool2` | 2.13.1 | Destination pooling |
| `reflections` | 0.10.2 | Component discovery |
| `glob` | 0.9.0 | Unix glob pattern matching |
| `guava` | 33.8.0-jre | Caching |
| `slf4j-jdk14` | 2.0.20 | SLF4J to JUL bridge |

### Security

| Library | Version | Purpose |
|---------|---------|---------|
| `bcprov-jdk18on` | 1.87 | Bouncy Castle crypto provider |
| `bcpkix-jdk18on` | 1.87 | Bouncy Castle PKIX/CMS |
| `bcutil-jdk18on` | 1.87 | Bouncy Castle utilities |

### Code Generation

| Library | Version | Purpose |
|---------|---------|---------|
| `lombok` | 1.18.48 | Reduce boilerplate (`provided` scope: used at compile time only, not in the JAR) |

---

## Test Dependencies

| Library | Version | Purpose |
|---------|---------|---------|
| `junit-jupiter-api` | 6.1.3 (managed via `junit-bom`) | JUnit 6 API |
| `junit-jupiter-engine` | 6.1.3 (managed via `junit-bom`) | JUnit 6 engine |
| `junit-platform-engine` | 6.1.3 (managed via `junit-bom`) | JUnit Platform engine SPI |
| `junit-platform-commons` | 6.1.3 (managed via `junit-bom`) | JUnit Platform shared utilities |
| `assertj-core` | 3.27.7 | Fluent assertions |
| `mockito-core` | 5.25.0 | Mocking framework |
| `mockito-junit-jupiter` | 5.25.0 | Mockito JUnit integration |
| `byte-buddy` | 1.18.17 | Mockito bytecode generation |
| `byte-buddy-agent` | 1.18.17 | Mockito Java agent |
| `mockwebserver` | 4.12.1 | HTTP mocking |
| `grpc-netty-shaded` | 1.86.0 (managed via `grpc-bom`) | gRPC server for the gRPC and Cloud Tasks tests |
| `okhttp-tls` | 4.12.1 | `HeldCertificate` fixtures for the certificate-loader unit tests (test scope only; runtime test certificates come from `CertificateUtils`) |
| `slf4j-simple` | 2.0.20 | Logging for tests |
| `testcontainers` | 1.21.4 | Container-based integration tests |
| `org.testcontainers:kafka` | 1.21.4 | Kafka container module |
| `org.testcontainers:rabbitmq` | 1.21.4 | RabbitMQ container module |
| `org.testcontainers:hivemq` | 1.21.4 | HiveMQ container module |
| `testcontainers-keycloak` | 3.9.1 (4.x needs Testcontainers 2) | Keycloak container for E2E tests |
| `keycloak-admin-client` | _(managed)_ | Keycloak admin API for E2E tests |
| `maven-invoker` | 3.3.0 | Programmatic Maven invocation |
| `awaitility` | 4.4.1 | Async condition polling |
| `system-stubs-core` | 2.1.8 | Environment variables for single unit tests |

---

## Provided by Keycloak

These are NOT bundled in the JAR — Keycloak provides them at runtime:

| Library | Purpose |
|---------|---------|
| `keycloak-core` | Core Keycloak types |
| `keycloak-server-spi` | Event listener SPI |
| `keycloak-services` | Keycloak services |
| `micrometer-core` | Metrics (Keycloak's metrics subsystem) |

---

## Version Management

Versions are managed in `pom.xml`. Jackson, Netty, gRPC, JUnit, OpenTelemetry, Reactor, the Azure SDK and the Google HTTP client and auth libraries are controlled via their BOMs, and Keycloak-provided dependency versions via the `keycloak-parent` BOM. BOM import order matters — the first BOM that manages an artifact wins — so every library BOM is imported before `keycloak-parent`, which (through `quarkus-bom`) would otherwise manage many of them down to older versions. Artifact families that must move together (AWS SDK, BouncyCastle, gRPC, protobuf and `protoc`, Testcontainers, ActiveMQ, Mockito, Byte Buddy, SLF4J, Lombok, JaCoCo) share one version property each, so a Dependabot update moves the whole family; `run-coverage-badge.ps1` reads `jacoco.version` from the POM.

To check for available updates:

```bash
mvn versions:display-dependency-updates
```

The command also lists versions that KETE must not move to yet. `.github/dependabot.yml` leaves them out and gives the reason next to each entry:

| Library | Stays | Reason |
|---------|-------|--------|
| Keycloak | 25.0.x | Compile target, the oldest supported version |
| Netty (`netty-bom`) | on its line | A new line changes defaults and has to move together with Reactor Netty and the Azure SDK |
| Reactor (`reactor-bom`) | below 2026.0 | Brings a Reactor Netty that the Azure SDK is not built for |
| Lettuce | below 6.9.0 | Later versions refuse the first commands to a Redis Cluster node, which loses events |
| Pulsar client | 4.0.x | Long-term support line; Pulsar 5 does not work in the relocated jar |
| `azure-storage-queue`, `azure-storage-common` | below 12.31.0 and 12.35.0 | Later versions use a service version that the Azurite emulator refuses. Pinned in `pom.xml` ahead of the Azure BOM |
| Kafka client | below 4.4.0 | Cannot send to the Azure Event Hubs emulator |
| Java-WebSocket | below 1.6.1 | Refuses header values with a line break and closes the connection on messages over 16 MiB |
| OkHttp | 4.x | SignalR and Socket.IO need version 4 |
| Testcontainers, `testcontainers-keycloak` | 1.x, 3.x | The next major versions rename modules and packages; they need one planned migration |


