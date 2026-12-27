# PostgreSQL PGMQ Destination

Stream Keycloak events to message queues in PostgreSQL, kept by the PGMQ extension.

| Property | Value |
|----------|-------|
| **`destination.kind`** | `postgresql-pgmq` |
| **Protocol** | PostgreSQL wire protocol (`pgmq.send`) |



## Compatible Systems

| System | Notes |
|--------|-------|
| **PostgreSQL with [PGMQ](https://github.com/pgmq/pgmq)** | PGMQ 1.5 or later; earlier versions have no message headers |
| **Supabase Queues** | Built on PGMQ. Check the version: older projects can still have PGMQ 1.4.4, which is too old |
| **Amazon RDS / Aurora for PostgreSQL** | AWS-managed PostgreSQL; install PGMQ as plain SQL |
| **Azure Database for PostgreSQL** | Azure-managed PostgreSQL; install PGMQ as plain SQL |
| **Google Cloud SQL for PostgreSQL** | GCP-managed PostgreSQL; install PGMQ as plain SQL |

PGMQ does not need the extension: its [installation guide](https://github.com/pgmq/pgmq/blob/main/INSTALLATION.md) also describes an installation as plain SQL, which works without superuser rights.

This query shows the installed version of the extension:

```sql
SELECT extversion FROM pg_extension WHERE extname = 'pgmq';
```



## Example Configurations

=== "PostgreSQL"

    ```bash
    kete.routes.postgresql.destination.kind=postgresql-pgmq
    kete.routes.postgresql.destination.host=postgresql.example.com
    kete.routes.postgresql.destination.database=events
    kete.routes.postgresql.destination.username=kete
    kete.routes.postgresql.destination.password=secret
    kete.routes.postgresql.destination.queue=keycloak_events
    ```

=== "PostgreSQL with TLS"

    ```bash
    kete.routes.postgresql.destination.kind=postgresql-pgmq
    kete.routes.postgresql.destination.host=postgresql.example.com
    kete.routes.postgresql.destination.database=events
    kete.routes.postgresql.destination.username=kete
    kete.routes.postgresql.destination.password=secret
    kete.routes.postgresql.destination.queue=keycloak_events
    kete.routes.postgresql.destination.tls.enabled=true
    kete.routes.postgresql.destination.tls.verify-hostname=true
    kete.routes.postgresql.destination.tls.trust-store.loader.kind=pem-file-path
    kete.routes.postgresql.destination.tls.trust-store.loader.path=/certs/ca.pem
    ```

=== "Queue per Realm"

    ```bash
    kete.routes.postgresql.destination.kind=postgresql-pgmq
    kete.routes.postgresql.destination.host=postgresql.example.com
    kete.routes.postgresql.destination.database=events
    kete.routes.postgresql.destination.username=kete
    kete.routes.postgresql.destination.password=secret
    kete.routes.postgresql.destination.queue=keycloak_${realmLowerCase}
    ```



## Features

- Persistent queues inside PostgreSQL, without a separate broker
- Events are stored as `jsonb`, so consumers can query them with SQL
- Event metadata as message headers
- TLS/SSL support with mutual TLS (mTLS)
- Username/password authentication
- Configurable connection and command timeouts
- Automatic reconnection
- Dynamic queue names (templating)

!!! tip "When to use PGMQ vs LISTEN/NOTIFY"
    Use **PGMQ** when events must be kept until a consumer has handled them, or when you need message headers.
    Use **[LISTEN/NOTIFY](postgresql-notify.md)** for simple, low-latency fire-and-forget messaging.



## Preparing the Queue

KETE does not create queues. Create the queue, and give KETE's role the rights it needs:

```sql
CREATE EXTENSION pgmq;
SELECT pgmq.create('keycloak_events');

CREATE ROLE kete LOGIN PASSWORD 'secret';
GRANT USAGE ON SCHEMA pgmq TO kete;
GRANT INSERT, SELECT (msg_id) ON pgmq.q_keycloak_events TO kete;
```

With these rights KETE can send events, but it cannot read or delete them. If the queue is missing, every event fails with `relation "pgmq.q_…" does not exist`.

Consumers read the events and delete them when they are done:

```sql
-- up to 10 events, hidden from other consumers for 30 seconds
SELECT msg_id, message, headers FROM pgmq.read('keycloak_events', 30, 10);

SELECT pgmq.delete('keycloak_events', 1);
```



## Configuration Properties

### Required Properties

| Property | Description | Example |
|----------|-------------|---------|
| `host` | PostgreSQL server hostname | `postgresql.example.com` |
| `database` | Database that has the queue | `events` |
| `username` | Role to log in with | `kete` |
| `queue` | Queue to send to (supports templating), at most 47 characters | `keycloak_events` |

### Optional Properties

| Property | Default | Description | Example |
|----------|---------|-------------|---------|
| `port` | `5432` | PostgreSQL server port | `6432` |
| `password` | `""` | Password of the role | `secret123` |
| `client-name` | `kete` | Name of the connection, shown as `application_name` in `pg_stat_activity` | `keycloak-events` |
| `connection-timeout-seconds` | `10` | Time limit in seconds for connecting and logging in (`0` means no limit) | `30` |
| `command-timeout-seconds` | `10` | Time limit in seconds for sending an event. The server is asked to cancel the statement, and a server that does not answer is given up 5 seconds later (`0` means no limit) | `30` |

### Dynamic Queues (Templating)

The `queue` property supports template variables:

```bash
# Dynamic queue per realm
kete.routes.postgresql.destination.queue=keycloak_${realmLowerCase}

# Dynamic queue per kind of event
kete.routes.postgresql.destination.queue=keycloak_${kindLowerCase}
```

Available variables: `${realmLowerCase}`, `${realmUpperCase}`, `${realmKebabCase}`, `${realmPascalCase}`, `${realmCamelCase}`, `${eventTypeLowerCase}`, `${eventTypeUpperCase}`, `${eventTypeKebabCase}`, `${eventTypePascalCase}`, `${eventTypeCamelCase}`, `${kindLowerCase}`, `${kindUpperCase}`, `${kindKebabCase}`, `${kindPascalCase}`, `${kindCamelCase}`, `${resourceTypeLowerCase}`, `${resourceTypeUpperCase}`, `${resourceTypeKebabCase}`, `${resourceTypePascalCase}`, `${resourceTypeCamelCase}`, `${operationTypeLowerCase}`, `${operationTypeUpperCase}`, `${operationTypeKebabCase}`, `${operationTypePascalCase}`, `${operationTypeCamelCase}`, `${resultLowerCase}`, `${resultUpperCase}`, `${resultKebabCase}`, `${resultPascalCase}`, `${resultCamelCase}`. The `${resourceType…}` and `${operationType…}` variables have a value only for admin events, see [Variables Without a Value](overview.md#variables-without-a-value)

Every queue that a template can produce must exist. PGMQ does not distinguish upper and lower case in queue names.

### Custom Headers

Custom headers are added to the PGMQ message headers:

```bash
kete.routes.postgresql.destination.headers.X-Source=keycloak
kete.routes.postgresql.destination.headers.X-Environment=production
```

The standard `eventkind`, `eventtype` and `contenttype` headers are always added and override any custom header with the same name.

### Message Body

PGMQ stores messages as `jsonb`, so use the default `json` serializer (or a `template` that produces JSON). PostgreSQL rejects the events of other serializers. `content-encoding` and `content-transfer-encoding` are not applied.

`jsonb` cannot hold a NUL character or one half of a character that needs two (a lone surrogate). Depending on Keycloak's own database, anybody can send a NUL in the username of a failed login, so KETE replaces both with `�` (U+FFFD) instead of losing the event.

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

### Example 1: Basic Queue

```bash
kete.routes.postgresql.destination.kind=postgresql-pgmq
kete.routes.postgresql.realm-matchers.realm=list:master
kete.routes.postgresql.destination.host=postgresql.example.com
kete.routes.postgresql.destination.database=events
kete.routes.postgresql.destination.username=kete
kete.routes.postgresql.destination.password=secret
kete.routes.postgresql.destination.queue=keycloak_events
```

### Example 2: PostgreSQL with mTLS

```bash
kete.routes.secure-postgresql.destination.kind=postgresql-pgmq
kete.routes.secure-postgresql.destination.host=postgresql.example.com
kete.routes.secure-postgresql.destination.database=events
kete.routes.secure-postgresql.destination.username=kete
kete.routes.secure-postgresql.destination.password=secret
kete.routes.secure-postgresql.destination.queue=keycloak_events
kete.routes.secure-postgresql.destination.tls.enabled=true
kete.routes.secure-postgresql.destination.tls.verify-hostname=true
kete.routes.secure-postgresql.destination.tls.key-store.loader.kind=pkcs12-file-path
kete.routes.secure-postgresql.destination.tls.key-store.loader.path=/certs/client.p12
kete.routes.secure-postgresql.destination.tls.key-store.password=keystorepass
kete.routes.secure-postgresql.destination.tls.trust-store.loader.kind=pem-file-path
kete.routes.secure-postgresql.destination.tls.trust-store.loader.path=/certs/ca.pem
```

### Example 3: Separate Queues for User and Admin Events

```bash
kete.routes.postgresql.destination.kind=postgresql-pgmq
kete.routes.postgresql.destination.host=postgresql.example.com
kete.routes.postgresql.destination.database=events
kete.routes.postgresql.destination.username=kete
kete.routes.postgresql.destination.password=secret
kete.routes.postgresql.destination.queue=keycloak_${kindLowerCase}
kete.routes.postgresql.destination.headers.X-Source=keycloak
```

This needs the queues `keycloak_event` and `keycloak_admin_event`.



## Quick Starts

| Broker | Quickstart |
|--------|------------|
| PostgreSQL | [postgresql-pgmq-postgresql](https://github.com/FortuneN/kete/tree/release/quick-starts/postgresql-pgmq-postgresql/) |
| Amazon RDS | [postgresql-pgmq-amazon-rds](https://github.com/FortuneN/kete/tree/release/quick-starts/postgresql-pgmq-amazon-rds/) |
| Azure Database for PostgreSQL | [postgresql-pgmq-azure-database-for-postgresql](https://github.com/FortuneN/kete/tree/release/quick-starts/postgresql-pgmq-azure-database-for-postgresql/) |
| Google Cloud SQL | [postgresql-pgmq-google-cloud-sql](https://github.com/FortuneN/kete/tree/release/quick-starts/postgresql-pgmq-google-cloud-sql/) |
| Supabase | [postgresql-pgmq-supabase](https://github.com/FortuneN/kete/tree/release/quick-starts/postgresql-pgmq-supabase/) |



## See Also

- [PostgreSQL LISTEN/NOTIFY Destination](postgresql-notify.md) — Fire-and-forget alternative without an extension
- [Serializers](../serializers/overview.md)
- [Matchers](../matchers/overview.md)
- [Event Types](../event-types.md)
- [Certificate Loaders](../certificate-loaders/overview.md)
