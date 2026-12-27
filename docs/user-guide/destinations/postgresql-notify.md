# PostgreSQL LISTEN/NOTIFY Destination

Stream Keycloak events to PostgreSQL using `LISTEN` and `NOTIFY`.

| Property | Value |
|----------|-------|
| **`destination.kind`** | `postgresql-notify` |
| **Protocol** | PostgreSQL wire protocol (`pg_notify`) |



## Compatible Systems

| System | Notes |
|--------|-------|
| **PostgreSQL** | `LISTEN` and `NOTIFY` are built in; no extension is needed |
| **Amazon RDS / Aurora for PostgreSQL** | AWS-managed PostgreSQL |
| **Azure Database for PostgreSQL** | Azure-managed PostgreSQL |
| **Google Cloud SQL for PostgreSQL** | GCP-managed PostgreSQL |
| **Supabase** | Managed PostgreSQL |

KETE can connect through a pooler such as PgBouncer. A listener cannot when the pooler works in transaction mode, because `LISTEN` belongs to one server connection.

!!! note "Limitations"
    - `NOTIFY` is fire-and-forget. Messages are not stored and are lost if nobody is listening. For persistent messaging, use [PostgreSQL PGMQ](postgresql-pgmq.md) instead.
    - PostgreSQL refuses a payload of 8,000 bytes or more, see [Payload Size](#payload-size).



## Example Configurations

=== "PostgreSQL"

    ```bash
    kete.routes.postgresql.destination.kind=postgresql-notify
    kete.routes.postgresql.destination.host=postgresql.example.com
    kete.routes.postgresql.destination.database=events
    kete.routes.postgresql.destination.username=kete
    kete.routes.postgresql.destination.password=secret
    kete.routes.postgresql.destination.channel=keycloak-events
    ```

=== "PostgreSQL with TLS"

    ```bash
    kete.routes.postgresql.destination.kind=postgresql-notify
    kete.routes.postgresql.destination.host=postgresql.example.com
    kete.routes.postgresql.destination.database=events
    kete.routes.postgresql.destination.username=kete
    kete.routes.postgresql.destination.password=secret
    kete.routes.postgresql.destination.channel=keycloak-events
    kete.routes.postgresql.destination.tls.enabled=true
    kete.routes.postgresql.destination.tls.verify-hostname=true
    kete.routes.postgresql.destination.tls.trust-store.loader.kind=pem-file-path
    kete.routes.postgresql.destination.tls.trust-store.loader.path=/certs/ca.pem
    ```

=== "Channel per Realm"

    ```bash
    kete.routes.postgresql.destination.kind=postgresql-notify
    kete.routes.postgresql.destination.host=postgresql.example.com
    kete.routes.postgresql.destination.database=events
    kete.routes.postgresql.destination.username=kete
    kete.routes.postgresql.destination.password=secret
    kete.routes.postgresql.destination.channel=keycloak-events-${realmLowerCase}
    ```



## Features

- Publish/subscribe messaging without a broker next to the database
- No extension, table or special right is needed: every role may send a notification
- TLS/SSL support with mutual TLS (mTLS)
- Username/password authentication
- Configurable connection and command timeouts
- Automatic reconnection
- Dynamic channel names (templating)

!!! warning "No Message Headers"
    A notification consists of a channel and a text; there is no place for headers. For header support, use [PostgreSQL PGMQ](postgresql-pgmq.md).



## Configuration Properties

### Required Properties

| Property | Description | Example |
|----------|-------------|---------|
| `host` | PostgreSQL server hostname | `postgresql.example.com` |
| `database` | Database to connect to. Only listeners in the same database receive the events | `events` |
| `username` | Role to log in with | `kete` |
| `channel` | Channel to notify (supports templating), at most 63 bytes | `keycloak-events` |

### Optional Properties

| Property | Default | Description | Example |
|----------|---------|-------------|---------|
| `port` | `5432` | PostgreSQL server port | `6432` |
| `password` | `""` | Password of the role | `secret123` |
| `client-name` | `kete` | Name of the connection, shown as `application_name` in `pg_stat_activity` | `keycloak-events` |
| `connection-timeout-seconds` | `10` | Time limit in seconds for connecting and logging in (`0` means no limit) | `30` |
| `command-timeout-seconds` | `10` | Time limit in seconds for sending an event. The server is asked to cancel the statement, and a server that does not answer is given up 5 seconds later (`0` means no limit) | `30` |
| `content-encoding` | _(empty)_ | Compress the event payload (`gzip`, `deflate`) — see [Content Encodings](../content-encodings/overview.md). Needs `content-transfer-encoding=base64`: the payload is sent as text, which would corrupt compressed bytes | `gzip` |
| `content-transfer-encoding` | _(empty)_ | Encode the event payload (`base64`) — see [Content Transfer Encodings](../content-transfer-encodings/overview.md) | `base64` |

### Dynamic Channels (Templating)

The `channel` property supports template variables:

```bash
# Dynamic channel per realm
kete.routes.postgresql.destination.channel=keycloak-${realmLowerCase}-events

# Dynamic channel per event type
kete.routes.postgresql.destination.channel=keycloak-${eventTypeLowerCase}
```

Available variables: `${realmLowerCase}`, `${realmUpperCase}`, `${realmKebabCase}`, `${realmPascalCase}`, `${realmCamelCase}`, `${eventTypeLowerCase}`, `${eventTypeUpperCase}`, `${eventTypeKebabCase}`, `${eventTypePascalCase}`, `${eventTypeCamelCase}`, `${kindLowerCase}`, `${kindUpperCase}`, `${kindKebabCase}`, `${kindPascalCase}`, `${kindCamelCase}`, `${resourceTypeLowerCase}`, `${resourceTypeUpperCase}`, `${resourceTypeKebabCase}`, `${resourceTypePascalCase}`, `${resourceTypeCamelCase}`, `${operationTypeLowerCase}`, `${operationTypeUpperCase}`, `${operationTypeKebabCase}`, `${operationTypePascalCase}`, `${operationTypeCamelCase}`, `${resultLowerCase}`, `${resultUpperCase}`, `${resultKebabCase}`, `${resultPascalCase}`, `${resultCamelCase}`. The `${resourceType…}` and `${operationType…}` variables have a value only for admin events, see [Variables Without a Value](overview.md#variables-without-a-value)

KETE uses the name exactly as it is configured. `LISTEN` turns a name without quotes into lower case, so put names with upper case letters or hyphens in double quotes:

```sql
LISTEN "keycloak-events";
```

### Message Body

The payload is text. Binary serializers (`avro`, `cbor`, `protobuf`, `smile`) and `content-encoding` therefore need `content-transfer-encoding=base64`; without it the payload is corrupted. PostgreSQL cannot store a NUL character in a text, so KETE replaces it with `�` (U+FFFD).

### Payload Size

PostgreSQL refuses a payload of 8,000 bytes or more with `payload string too long`. KETE then logs the event as failed and counts it in the metric `kete.events.failed.total`; the events after it are not affected.

Such events do occur: admin events that include the representation of a realm or client are often larger, and up to Keycloak 26.4 anybody can cause one by trying to log in with a very long username. Use [PostgreSQL PGMQ](postgresql-pgmq.md) when every event must arrive. To make room, compress the payload with `content-encoding=gzip` and `content-transfer-encoding=base64`, or send only the fields you need with the [template serializer](../serializers/template.md).

### Authentication

KETE logs in with `username` and `password`; the server chooses the method (`scram-sha-256`, `md5` or `password`). Leave out `password` when `pg_hba.conf` needs none (`trust`, `cert`).

### TLS Properties

See [TLS & mTLS](overview.md#tls-mtls) for full details on TLS options.

| Property | Default | Description |
|----------|---------|-------------|
| `tls.enabled` | `false` | Enable TLS. The connection is never encrypted when this is `false`, also when the server offers it |
| `tls.verify-hostname` | `false` | Verify the server's hostname against its certificate. The certificate itself is always checked. Without this setting, KETE accepts a certificate for any host from an authority it trusts, and that includes the public ones in Java |
| `tls.key-store.*` | - | Client certificate for mTLS (`clientcert=verify-ca` or `verify-full` in `pg_hba.conf`) |
| `tls.trust-store.*` | - | CA certificates |



## Configuration Examples

### Example 1: Basic Notifications

```bash
kete.routes.postgresql.destination.kind=postgresql-notify
kete.routes.postgresql.realm-matchers.realm=list:master
kete.routes.postgresql.destination.host=postgresql.example.com
kete.routes.postgresql.destination.database=events
kete.routes.postgresql.destination.username=kete
kete.routes.postgresql.destination.password=secret
kete.routes.postgresql.destination.channel=keycloak-events
```

### Example 2: PostgreSQL with mTLS

```bash
kete.routes.secure-postgresql.destination.kind=postgresql-notify
kete.routes.secure-postgresql.destination.host=postgresql.example.com
kete.routes.secure-postgresql.destination.database=events
kete.routes.secure-postgresql.destination.username=kete
kete.routes.secure-postgresql.destination.password=secret
kete.routes.secure-postgresql.destination.channel=keycloak-events
kete.routes.secure-postgresql.destination.tls.enabled=true
kete.routes.secure-postgresql.destination.tls.verify-hostname=true
kete.routes.secure-postgresql.destination.tls.key-store.loader.kind=pkcs12-file-path
kete.routes.secure-postgresql.destination.tls.key-store.loader.path=/certs/client.p12
kete.routes.secure-postgresql.destination.tls.key-store.password=keystorepass
kete.routes.secure-postgresql.destination.tls.trust-store.loader.kind=pem-file-path
kete.routes.secure-postgresql.destination.tls.trust-store.loader.path=/certs/ca.pem
```

### Example 3: Compressed Payloads

```bash
kete.routes.compressed-postgresql.destination.kind=postgresql-notify
kete.routes.compressed-postgresql.destination.host=postgresql.example.com
kete.routes.compressed-postgresql.destination.database=events
kete.routes.compressed-postgresql.destination.username=kete
kete.routes.compressed-postgresql.destination.password=secret
kete.routes.compressed-postgresql.destination.channel=keycloak-events
kete.routes.compressed-postgresql.destination.content-encoding=gzip
kete.routes.compressed-postgresql.destination.content-transfer-encoding=base64
```



## Quick Starts

| Broker | Quickstart |
|--------|------------|
| PostgreSQL | [postgresql-notify-postgresql](https://github.com/FortuneN/kete/tree/release/quick-starts/postgresql-notify-postgresql/) |
| Amazon RDS | [postgresql-notify-amazon-rds](https://github.com/FortuneN/kete/tree/release/quick-starts/postgresql-notify-amazon-rds/) |
| Azure Database for PostgreSQL | [postgresql-notify-azure-database-for-postgresql](https://github.com/FortuneN/kete/tree/release/quick-starts/postgresql-notify-azure-database-for-postgresql/) |
| Google Cloud SQL | [postgresql-notify-google-cloud-sql](https://github.com/FortuneN/kete/tree/release/quick-starts/postgresql-notify-google-cloud-sql/) |
| Supabase | [postgresql-notify-supabase](https://github.com/FortuneN/kete/tree/release/quick-starts/postgresql-notify-supabase/) |



## See Also

- [PostgreSQL PGMQ Destination](postgresql-pgmq.md) — Persistent alternative with message headers
- [Serializers](../serializers/overview.md)
- [Matchers](../matchers/overview.md)
- [Event Types](../event-types.md)
- [Certificate Loaders](../certificate-loaders/overview.md)
