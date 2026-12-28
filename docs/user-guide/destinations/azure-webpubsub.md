# Azure Web PubSub Destination

Stream Keycloak events to Azure Web PubSub.

| Property | Value |
|----------|-------|
| **`destination.kind`** | `azure-webpubsub` |
| **Protocol** | Azure Web PubSub REST API (SDK) |



## Compatible Systems

| System | Notes |
|--------|-------|
| **Azure Web PubSub** | Fully managed real-time messaging service |



## Example Configurations

=== "Connection String"

    ```bash
    kete.routes.wps.destination.kind=azure-webpubsub
    kete.routes.wps.destination.connection-string=Endpoint=https://my-webpubsub.webpubsub.azure.com;AccessKey=your-access-key;Version=1.0;
    kete.routes.wps.destination.hub=keycloak_events
    ```

=== "Send to Group"

    ```bash
    kete.routes.wps.destination.kind=azure-webpubsub
    kete.routes.wps.destination.connection-string=Endpoint=https://my-webpubsub.webpubsub.azure.com;AccessKey=your-access-key;Version=1.0;
    kete.routes.wps.destination.hub=keycloak_events
    kete.routes.wps.destination.group=admin-events
    ```

=== "Managed Identity"

    ```bash
    kete.routes.wps.destination.kind=azure-webpubsub
    kete.routes.wps.destination.authentication-type=managed-identity
    kete.routes.wps.destination.endpoint=https://my-webpubsub.webpubsub.azure.com
    kete.routes.wps.destination.hub=keycloak_events
    ```

=== "Default Azure Credential"

    ```bash
    kete.routes.wps.destination.kind=azure-webpubsub
    kete.routes.wps.destination.authentication-type=default-azure-credential
    kete.routes.wps.destination.endpoint=https://my-webpubsub.webpubsub.azure.com
    kete.routes.wps.destination.hub=keycloak_events
    ```



## Features

- Azure Web PubSub SDK integration
- Send messages to all connected clients or a specific group
- Automatic content type detection: JSON and text payloads are sent as text messages, binary and compressed payloads as binary (`application/octet-stream`) messages
- Three authentication methods: connection string, managed identity, default Azure credential
- Hub and group name templating with variables
- TLS/mTLS support



## Configuration Properties

### Required Properties

| Property | Description | Example |
|----------|-------------|---------|
| `destination.kind` | Must be `azure-webpubsub` | `azure-webpubsub` |
| `destination.hub` | Hub name for message routing (supports templating). Must start with a letter and contain only letters, digits and `_` — the service rejects hyphens | `keycloak_events` |
| `destination.connection-string` | Azure Web PubSub connection string (required for `connection-string` auth). A `Port` in it is used as well | `Endpoint=https://...;AccessKey=...;Version=1.0;` |
| `destination.endpoint` | Azure Web PubSub endpoint URL (required for `managed-identity` / `default-azure-credential` auth) | `https://my-webpubsub.webpubsub.azure.com` |

### Optional Properties

| Property | Default | Description | Example |
|----------|---------|-------------|---------|
| `destination.authentication-type` | _(empty)_ | Authentication method: `connection-string`, `managed-identity`, or `default-azure-credential` | `managed-identity` |
| `destination.managed-identity-client-id` | _(empty)_ | Client ID for user-assigned managed identity (only for `managed-identity` auth) | `12345678-...` |
| `destination.group` | _(empty)_ | Group to send messages to — if empty, sends to all clients (supports templating) | `admin-events` |
| `destination.timeout-seconds` | `10` | Limit in seconds for connecting and for each read or write. It does not limit the wait for an answer from a service that accepts the request and then stays silent, see `response-timeout-seconds`. The SDK tries up to four times before the send fails, and only then KETE's [retry](../retry.md) starts | `30` |
| `destination.response-timeout-seconds` | _(Azure SDK default: 60)_ | Limit in seconds for the wait for an answer to each attempt. Set it to give up sooner on a service that accepts the event and then stays silent | `15` |
| `destination.content-encoding` | _(empty)_ | Compress the event payload (`gzip`, `deflate`) — see [Content Encodings](../content-encodings/overview.md). The clients receive a binary message | `gzip` |
| `destination.content-transfer-encoding` | _(empty)_ | Encode the event payload (`base64`) — see [Content Transfer Encodings](../content-transfer-encodings/overview.md). With the `json` serializer the message is still announced as JSON although Base64 text is not valid JSON, so use it only with a text serializer such as `xml` or `template` | `base64` |

### Start-Up Check

At start-up KETE only checks that the service can be reached. A wrong key, a missing role or a missing permission is not noticed there; it shows up as a failed send in the Keycloak log with the first event. A hub does not have to be created first.

### Dynamic Hub / Group (Templating)

The `hub` and `group` properties support template variables (the substituted hub name must still contain only letters, digits and `_`):

```bash
# Dynamic hub per realm
kete.routes.wps.destination.hub=keycloak_events_${realmLowerCase}

# Dynamic group per event type
kete.routes.wps.destination.group=${eventTypeLowerCase}
```

Available variables: `${realmLowerCase}`, `${realmUpperCase}`, `${realmKebabCase}`, `${realmPascalCase}`, `${realmCamelCase}`, `${eventTypeLowerCase}`, `${eventTypeUpperCase}`, `${eventTypeKebabCase}`, `${eventTypePascalCase}`, `${eventTypeCamelCase}`, `${kindLowerCase}`, `${kindUpperCase}`, `${kindKebabCase}`, `${kindPascalCase}`, `${kindCamelCase}`, `${resourceTypeLowerCase}`, `${resourceTypeUpperCase}`, `${resourceTypeKebabCase}`, `${resourceTypePascalCase}`, `${resourceTypeCamelCase}`, `${operationTypeLowerCase}`, `${operationTypeUpperCase}`, `${operationTypeKebabCase}`, `${operationTypePascalCase}`, `${operationTypeCamelCase}`, `${resultLowerCase}`, `${resultUpperCase}`, `${resultKebabCase}`, `${resultPascalCase}`, `${resultCamelCase}`. The `${resourceType…}` and `${operationType…}` variables have a value only for admin events, see [Variables Without a Value](overview.md#variables-without-a-value)

### Authentication

#### Connection String (Default)

Authentication via access key embedded in the connection string:

```bash
kete.routes.wps.destination.connection-string=Endpoint=https://<resource-name>.webpubsub.azure.com;AccessKey=<your-access-key>;Version=1.0;
```

#### Managed Identity

Authentication via Azure Managed Identity (system-assigned or user-assigned):

```bash
kete.routes.wps.destination.authentication-type=managed-identity
kete.routes.wps.destination.endpoint=https://my-webpubsub.webpubsub.azure.com
# Optional: specify client ID for user-assigned managed identity
kete.routes.wps.destination.managed-identity-client-id=12345678-1234-1234-1234-123456789012
```

#### Default Azure Credential

Authentication via the Azure Identity SDK credential chain (`DefaultAzureCredential`), which tries managed identity, environment variables, Azure CLI, and other credential sources:

```bash
kete.routes.wps.destination.authentication-type=default-azure-credential
kete.routes.wps.destination.endpoint=https://my-webpubsub.webpubsub.azure.com
```

### TLS Properties

See [TLS & mTLS](overview.md#tls-mtls) for full details on TLS options.

| Property | Default | Description |
|----------|---------|-------------|
| `destination.tls.enabled` | `false` | Apply the `tls.*` trust and key stores; the endpoint URL decides whether TLS is used |
| `destination.tls.key-store.*` | - | Client certificate for mTLS |
| `destination.tls.trust-store.*` | - | CA certificates |

!!! note "Azure Web PubSub TLS"
    When connecting to the real Azure Web PubSub service, TLS is handled automatically via HTTPS in the connection string — no explicit TLS configuration needed. TLS properties are useful when connecting through a proxy or custom endpoint.



## Configuration Examples

### Example 1: Production Setup — Broadcast to All Clients

```bash
kete.routes.prod.destination.kind=azure-webpubsub
kete.routes.prod.realm-matchers.realm=list:master
kete.routes.prod.event-matchers.filter=glob:*
kete.routes.prod.destination.connection-string=Endpoint=https://prod-webpubsub.webpubsub.azure.com;AccessKey=your-production-key;Version=1.0;
kete.routes.prod.destination.hub=keycloak_events
kete.routes.prod.destination.timeout-seconds=30
```

### Example 2: Send to Specific Group

```bash
kete.routes.admin.destination.kind=azure-webpubsub
kete.routes.admin.realm-matchers.realm=list:master
# admin event types are RESOURCETYPE_OPERATIONTYPE; this also matches the user events CLIENT_UPDATE, CLIENT_DELETE and CUSTOM_REQUIRED_ACTION
kete.routes.admin.event-matchers.filter=regex:.+_(CREATE|UPDATE|DELETE|ACTION)
kete.routes.admin.destination.connection-string=Endpoint=https://my-webpubsub.webpubsub.azure.com;AccessKey=your-key;Version=1.0;
kete.routes.admin.destination.hub=keycloak_events
kete.routes.admin.destination.group=admin-events
```

### Example 3: Managed Identity

```bash
kete.routes.mi.destination.kind=azure-webpubsub
kete.routes.mi.realm-matchers.realm=list:master
kete.routes.mi.event-matchers.filter=glob:*
kete.routes.mi.destination.authentication-type=managed-identity
kete.routes.mi.destination.endpoint=https://my-webpubsub.webpubsub.azure.com
kete.routes.mi.destination.hub=keycloak_events
```

### Example 4: Connection String from Environment Variable

```bash
kete.routes.env.destination.kind=azure-webpubsub
kete.routes.env.realm-matchers.realm=list:master
kete.routes.env.event-matchers.filter=glob:*
kete.routes.env.destination.connection-string=${env:AZURE_WEBPUBSUB_CONNECTION_STRING}
kete.routes.env.destination.hub=keycloak_events
```

`${env:AZURE_WEBPUBSUB_CONNECTION_STRING}` makes KETE read the value from the environment variable `AZURE_WEBPUBSUB_CONNECTION_STRING`, see [Values From Other Environment Variables](../configuration.md#values-from-other-environment-variables). KETE does not replace the short form `${AZURE_WEBPUBSUB_CONNECTION_STRING}`; Docker Compose or a shell does that.



## Quick Starts

| Quick Start | Description |
|-------------|-------------|
| [azure-webpubsub](https://github.com/FortuneN/kete/tree/release/quick-starts/azure-webpubsub) | Azure Web PubSub (real cloud) |
| [azure-webpubsub-emulator](https://github.com/FortuneN/kete/tree/release/quick-starts/azure-webpubsub-emulator) | Azure Web PubSub Mock (local) |



## See Also

- [Serializers](../serializers/overview.md) - Choose JSON, YAML, CBOR, Properties, etc.
- [Matchers](../matchers/overview.md) - Filter events by realm, type, resource, operation
- [Event Types](../event-types.md) - List of all event types
- [Certificate Loaders](../certificate-loaders/overview.md) - For TLS configuration
