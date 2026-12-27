# SQL Server Service Broker Destination

Stream Keycloak events to SQL Server queues, kept by Service Broker.

| Property | Value |
|----------|-------|
| **`destination.kind`** | `sqlserver-service-broker` |
| **Protocol** | TDS (`BEGIN DIALOG` and `SEND`) |



## Compatible Systems

| System | Notes |
|--------|-------|
| **SQL Server** | Service Broker is built in |
| **Azure SQL Managed Instance** | Azure-managed SQL Server. Service Broker is on in new databases and [cannot be turned on or off](https://learn.microsoft.com/en-us/azure/azure-sql/managed-instance/transact-sql-tsql-differences-sql-server) |
| **Amazon RDS for SQL Server** | AWS-managed SQL Server. Multi-AZ instances need [extra steps](https://repost.aws/knowledge-center/rds-sql-server-enable-service-broker) to turn on Service Broker |
| **Google Cloud SQL for SQL Server** | GCP-managed SQL Server. Google [does not support](https://docs.cloud.google.com/sql/docs/sqlserver/features) the endpoints that connect Service Broker to other servers, so the consumer has to use the same instance |

!!! warning "Not Azure SQL Database"
    **Azure SQL Database** [does not support Service Broker](https://learn.microsoft.com/en-us/azure/azure-sql/database/features-comparison). In Azure, use Azure SQL Managed Instance or SQL Server on a virtual machine, or send the events to [Azure Service Bus](azure-servicebus.md) instead.

!!! note "Editions"
    Microsoft lists Service Broker for the Enterprise and Standard editions, and as ["client only"](https://learn.microsoft.com/en-us/sql/linux/sql-server-linux-editions-and-components-2022) for Web and Express. The Developer edition has every feature, but it is licensed for development and testing only.



## Example Configurations

=== "SQL Server"

    ```bash
    kete.routes.sqlserver.destination.kind=sqlserver-service-broker
    kete.routes.sqlserver.destination.host=sqlserver.example.com
    kete.routes.sqlserver.destination.database=events
    kete.routes.sqlserver.destination.username=kete
    kete.routes.sqlserver.destination.password=secret
    kete.routes.sqlserver.destination.from-service=keycloak
    kete.routes.sqlserver.destination.to-service=keycloak-events
    ```

=== "SQL Server with TLS"

    ```bash
    kete.routes.sqlserver.destination.kind=sqlserver-service-broker
    kete.routes.sqlserver.destination.host=sqlserver.example.com
    kete.routes.sqlserver.destination.database=events
    kete.routes.sqlserver.destination.username=kete
    kete.routes.sqlserver.destination.password=secret
    kete.routes.sqlserver.destination.from-service=keycloak
    kete.routes.sqlserver.destination.to-service=keycloak-events
    kete.routes.sqlserver.destination.tls.enabled=true
    kete.routes.sqlserver.destination.tls.verify-hostname=true
    kete.routes.sqlserver.destination.tls.trust-store.loader.kind=pem-file-path
    kete.routes.sqlserver.destination.tls.trust-store.loader.path=/certs/ca.pem
    ```

=== "Service per Realm"

    ```bash
    kete.routes.sqlserver.destination.kind=sqlserver-service-broker
    kete.routes.sqlserver.destination.host=sqlserver.example.com
    kete.routes.sqlserver.destination.database=events
    kete.routes.sqlserver.destination.username=kete
    kete.routes.sqlserver.destination.password=secret
    kete.routes.sqlserver.destination.from-service=keycloak
    kete.routes.sqlserver.destination.to-service=keycloak-events-${realmLowerCase}
    ```



## Features

- Persistent queues inside SQL Server, without a separate broker
- Checks that each event reached the queue, which `SEND` alone does not tell
- Works with a login that can send events but not read them
- TLS/SSL support
- Username/password authentication (SQL Server login)
- Compression with `content-encoding`
- Configurable connection and command timeouts
- Automatic reconnection
- Dynamic service names and message types (templating)

!!! warning "No Message Headers"
    A Service Broker message consists of a message type and a body; there is no place for headers. The name of the message type can carry one value, see [Dynamic Services (Templating)](#dynamic-services-templating).



## Preparing the Services

KETE does not create queues or services. It needs one service to send from and one that receives the events, each with its own queue:

```sql
CREATE DATABASE events;
GO

USE events;
GO

-- the service KETE sends from
CREATE QUEUE [keycloak];
CREATE SERVICE [keycloak] ON QUEUE [keycloak];

-- the service that receives the events
CREATE QUEUE [keycloak-events];
CREATE SERVICE [keycloak-events] ON QUEUE [keycloak-events] ([DEFAULT]);
GO

CREATE LOGIN kete WITH PASSWORD = '<your-password>', DEFAULT_DATABASE = events;
CREATE USER kete FOR LOGIN kete;
GRANT RECEIVE ON [keycloak] TO kete;
GRANT SEND ON SERVICE::[keycloak-events] TO kete;
```

With these rights KETE can send events, but it cannot read them. A contract of your own also needs `GRANT REFERENCES ON CONTRACT::[…] TO kete`.

Service Broker is on in a new database. It can be off in a database that was restored or attached. This query shows it, and `ALTER DATABASE events SET ENABLE_BROKER` turns it on:

```sql
SELECT is_broker_enabled FROM sys.databases WHERE name = 'events';
```

### Receiving Events

Consumers take the messages of one event out of the queue, handle them and end the conversation:

```sql
DECLARE @conversation uniqueidentifier;
DECLARE @messages TABLE (conversation_handle uniqueidentifier, message_type_name sysname, event varchar(max) COLLATE Latin1_General_100_CI_AS_SC_UTF8);

BEGIN TRANSACTION;

-- waits up to 5 seconds for an event
WAITFOR (RECEIVE conversation_handle, message_type_name, message_body FROM [keycloak-events] INTO @messages), TIMEOUT 5000;

SELECT event FROM @messages WHERE message_type_name = 'DEFAULT';

SELECT TOP (1) @conversation = conversation_handle FROM @messages;
IF @conversation IS NOT NULL END CONVERSATION @conversation;

COMMIT;
```

- KETE sends every event in a conversation of its own. After the event comes a message of the type `http://schemas.microsoft.com/SQL/ServiceBroker/EndDialog`, which has no body.
- A consumer has to end each conversation. Otherwise SQL Server keeps it, and `sys.conversation_endpoints` grows with every event.
- Events are UTF-8. The collation in the example makes SQL Server read them correctly; a simple `CAST(message_body AS varchar(max))` damages every character outside ASCII.

### When an Event Cannot Be Delivered

| Situation | What happens |
|-----------|--------------|
| The service does not exist, or no route leads to it | The event fails with `The target service name could not be found` or `No route matches the destination service name` |
| The service is in another database of the server, which the database of KETE has no access to | The event fails with `An exception occurred while enqueueing a message in the target queue`. Keep both services in one database |
| The service does not support the contract, or its message type does not accept the content | The event fails with `The service … refused the event` |
| Service Broker is off in the database | The event fails with `The broker is disabled in the sender's database` |
| The queue of the service is off | SQL Server keeps the event and delivers it when the queue is on again. SQL Server itself turns a queue off when consumers have rolled back the same message five times |
| The service is on another server that does not answer within a quarter of a second | SQL Server keeps the event and delivers it later. When the other server refuses it then, the event is lost and KETE does not notice |

Nothing of these failed events stays in the database, so a [retry](../retry.md) does not deliver them twice. The texts are in the language of the login.

It is different when `command-timeout-seconds` ends or the connection breaks: KETE then cannot know whether SQL Server already has the event. It sends the event again, so a consumer can receive it twice.



## Configuration Properties

### Required Properties

| Property | Description | Example |
|----------|-------------|---------|
| `host` | SQL Server hostname | `sqlserver.example.com` |
| `database` | Database that has the service KETE sends from | `events` |
| `username` | SQL Server login | `kete` |
| `from-service` | Service to send from | `keycloak` |
| `to-service` | Service that receives the events (supports templating) | `keycloak-events` |

SQL Server distinguishes upper and lower case in the names of services, contracts and message types.

### Optional Properties

| Property | Default | Description | Example |
|----------|---------|-------------|---------|
| `port` | `1433` | SQL Server port | `3342` |
| `password` | `""` | Password of the login | `secret123` |
| `contract` | `DEFAULT` | Contract of the conversations | `//example.com/KeycloakEvents` |
| `message-type` | `DEFAULT` | Message type of the events (supports templating). The contract has to allow the initiator to send it | `//example.com/KeycloakEvent` |
| `client-name` | `kete` | Name of the connection, shown as `program_name` in `sys.dm_exec_sessions` | `keycloak-events` |
| `connection-timeout-seconds` | `10` | Time limit in seconds for connecting and logging in (`0` means no limit) | `30` |
| `command-timeout-seconds` | `10` | Time limit in seconds for sending an event. The server is asked to cancel the statement, and a server that does not answer is given up 5 seconds later (`0` means no limit) | `30` |
| `content-encoding` | _(empty)_ | Compress the event payload (`gzip`, `deflate`) — see [Content Encodings](../content-encodings/overview.md). SQL Server can read `gzip` with `DECOMPRESS` | `gzip` |
| `content-transfer-encoding` | _(empty)_ | Encode the event payload (`base64`) — see [Content Transfer Encodings](../content-transfer-encodings/overview.md) | `base64` |

### Dynamic Services (Templating)

The `to-service` and `message-type` properties support template variables:

```bash
# Dynamic service per realm
kete.routes.sqlserver.destination.to-service=keycloak-events-${realmLowerCase}

# Dynamic message type per kind of event
kete.routes.sqlserver.destination.contract=//example.com/KeycloakEvents
kete.routes.sqlserver.destination.message-type=//example.com/${kindPascalCase}
```

Available variables: `${realmLowerCase}`, `${realmUpperCase}`, `${realmKebabCase}`, `${realmPascalCase}`, `${realmCamelCase}`, `${eventTypeLowerCase}`, `${eventTypeUpperCase}`, `${eventTypeKebabCase}`, `${eventTypePascalCase}`, `${eventTypeCamelCase}`, `${kindLowerCase}`, `${kindUpperCase}`, `${kindKebabCase}`, `${kindPascalCase}`, `${kindCamelCase}`, `${resourceTypeLowerCase}`, `${resourceTypeUpperCase}`, `${resourceTypeKebabCase}`, `${resourceTypePascalCase}`, `${resourceTypeCamelCase}`, `${operationTypeLowerCase}`, `${operationTypeUpperCase}`, `${operationTypeKebabCase}`, `${operationTypePascalCase}`, `${operationTypeCamelCase}`, `${resultLowerCase}`, `${resultUpperCase}`, `${resultKebabCase}`, `${resultPascalCase}`, `${resultCamelCase}`. The `${resourceType…}` and `${operationType…}` variables have a value only for admin events, see [Variables Without a Value](overview.md#variables-without-a-value)

Every service and message type that a template can produce must exist.

### Custom Headers

Service Broker messages have no headers, so `headers.*` properties and the standard `eventkind`, `eventtype` and `contenttype` headers are not sent. To tell user and admin events apart without reading the body, give them different message types, see [Example 3](#example-3-message-types-for-user-and-admin-events).

### Message Body

The body is sent as bytes, exactly as the serializer produced them. Binary serializers (`avro`, `cbor`, `protobuf`, `smile`) and `content-encoding` therefore work without `content-transfer-encoding=base64`.

### Authentication

KETE logs in with `username` and `password` (SQL Server authentication). SQL Server takes client certificates only for [connections from the same machine](https://learn.microsoft.com/en-us/sql/connect/jdbc/client-certification-authentication-for-loopback-scenarios), so mTLS is not available.

### TLS Properties

See [TLS & mTLS](overview.md#tls-mtls) for full details on TLS options.

| Property | Default | Description |
|----------|---------|-------------|
| `tls.enabled` | `false` | Enable TLS. When this is `false`, only the login is encrypted, without a check of the certificate, unless the server requires encryption. It then encrypts everything, and its certificate has to come from an authority that Java trusts |
| `tls.verify-hostname` | `false` | Verify the server's hostname against its certificate. The certificate itself is always checked. Without this setting, KETE accepts a certificate for any host from an authority it trusts, and that includes the public ones in Java |
| `tls.key-store.*` | - | Not used, see [Authentication](#authentication) |
| `tls.trust-store.*` | - | CA certificates |



## Configuration Examples

### Example 1: Basic Queue

```bash
kete.routes.sqlserver.destination.kind=sqlserver-service-broker
kete.routes.sqlserver.realm-matchers.realm=list:master
kete.routes.sqlserver.destination.host=sqlserver.example.com
kete.routes.sqlserver.destination.database=events
kete.routes.sqlserver.destination.username=kete
kete.routes.sqlserver.destination.password=secret
kete.routes.sqlserver.destination.from-service=keycloak
kete.routes.sqlserver.destination.to-service=keycloak-events
```

### Example 2: SQL Server with TLS and Compression

```bash
kete.routes.secure-sqlserver.destination.kind=sqlserver-service-broker
kete.routes.secure-sqlserver.destination.host=sqlserver.example.com
kete.routes.secure-sqlserver.destination.database=events
kete.routes.secure-sqlserver.destination.username=kete
kete.routes.secure-sqlserver.destination.password=secret
kete.routes.secure-sqlserver.destination.from-service=keycloak
kete.routes.secure-sqlserver.destination.to-service=keycloak-events
kete.routes.secure-sqlserver.destination.content-encoding=gzip
kete.routes.secure-sqlserver.destination.tls.enabled=true
kete.routes.secure-sqlserver.destination.tls.verify-hostname=true
kete.routes.secure-sqlserver.destination.tls.trust-store.loader.kind=pem-file-path
kete.routes.secure-sqlserver.destination.tls.trust-store.loader.path=/certs/ca.pem
```

### Example 3: Message Types for User and Admin Events

```bash
kete.routes.sqlserver.destination.kind=sqlserver-service-broker
kete.routes.sqlserver.destination.host=sqlserver.example.com
kete.routes.sqlserver.destination.database=events
kete.routes.sqlserver.destination.username=kete
kete.routes.sqlserver.destination.password=secret
kete.routes.sqlserver.destination.from-service=keycloak
kete.routes.sqlserver.destination.to-service=keycloak-events
kete.routes.sqlserver.destination.contract=//example.com/KeycloakEvents
kete.routes.sqlserver.destination.message-type=//example.com/${kindPascalCase}
```

This needs the message types `//example.com/Event` and `//example.com/AdminEvent`, and a contract that contains both:

```sql
CREATE MESSAGE TYPE [//example.com/Event] VALIDATION = NONE;
CREATE MESSAGE TYPE [//example.com/AdminEvent] VALIDATION = NONE;
CREATE CONTRACT [//example.com/KeycloakEvents] ([//example.com/Event] SENT BY INITIATOR, [//example.com/AdminEvent] SENT BY INITIATOR);
ALTER SERVICE [keycloak-events] (ADD CONTRACT [//example.com/KeycloakEvents]);
GRANT REFERENCES ON CONTRACT::[//example.com/KeycloakEvents] TO kete;
```



## Quick Starts

| Broker | Quickstart |
|--------|------------|
| SQL Server | [sqlserver-service-broker-sqlserver](https://github.com/FortuneN/kete/tree/release/quick-starts/sqlserver-service-broker-sqlserver/) |
| Amazon RDS | [sqlserver-service-broker-amazon-rds](https://github.com/FortuneN/kete/tree/release/quick-starts/sqlserver-service-broker-amazon-rds/) |
| Azure SQL Managed Instance | [sqlserver-service-broker-azure-sql-managed-instance](https://github.com/FortuneN/kete/tree/release/quick-starts/sqlserver-service-broker-azure-sql-managed-instance/) |
| Google Cloud SQL | [sqlserver-service-broker-google-cloud-sql](https://github.com/FortuneN/kete/tree/release/quick-starts/sqlserver-service-broker-google-cloud-sql/) |



## See Also

- [PostgreSQL PGMQ Destination](postgresql-pgmq.md) — Persistent queues in PostgreSQL
- [Serializers](../serializers/overview.md)
- [Matchers](../matchers/overview.md)
- [Event Types](../event-types.md)
- [Certificate Loaders](../certificate-loaders/overview.md)
