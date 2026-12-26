# SignalR Destination

Stream Keycloak events to ASP.NET SignalR hubs.

| Property | Value |
|----------|-------|
| **`destination.kind`** | `signalr` |
| **Protocol** | SignalR (over HTTP/WebSocket) |



## Compatible Systems

| System | Notes |
|--------|-------|
| **ASP.NET Core SignalR, built in** | The hub runs inside your own application, see [Built-In Hub](#built-in-hub) |
| **Azure SignalR Service, Default mode** | Your application owns the hub, Azure holds the connections, see [Azure SignalR Service](#azure-signalr-service) |
| **Azure SignalR Service, Serverless mode** | There is no hub application, see [Azure SignalR Service](#azure-signalr-service) |



## Example Configurations

=== "Built-In Hub"

    ```bash
    kete.routes.signalr.destination.kind=signalr
    kete.routes.signalr.destination.url=http://signalr-server:5000/hub
    kete.routes.signalr.destination.hub-method=SendEvent
    ```

=== "Azure SignalR (Default Mode)"

    ```bash
    # the hub of your own application, not the address of the Azure service
    kete.routes.azure-signalr.destination.kind=signalr
    kete.routes.azure-signalr.destination.url=https://my-app.example.com/events-hub
    kete.routes.azure-signalr.destination.hub-method=SendEvent
    ```

=== "Azure SignalR (Serverless Mode)"

    ```bash
    kete.routes.azure-serverless.destination.kind=signalr
    kete.routes.azure-serverless.destination.url=https://my-signalr.service.signalr.net/client/?hub=events
    kete.routes.azure-serverless.destination.hub-method=SendEvent
    kete.routes.azure-serverless.destination.access-token=eyJhbGc...
    ```

=== "With TLS"

    ```bash
    kete.routes.signalr-tls.destination.kind=signalr
    kete.routes.signalr-tls.destination.url=https://signalr-server.example.com/hub
    kete.routes.signalr-tls.destination.hub-method=SendEvent
    kete.routes.signalr-tls.destination.tls.enabled=true
    kete.routes.signalr-tls.destination.tls.trust-store.loader.kind=pem-file-path
    kete.routes.signalr-tls.destination.tls.trust-store.loader.path=/certs/ca.pem
    ```

=== "With Custom Headers"

    ```bash
    kete.routes.signalr-auth.destination.kind=signalr
    kete.routes.signalr-auth.destination.url=https://signalr.example.com/events-hub
    kete.routes.signalr-auth.destination.hub-method=ReceiveEvent
    kete.routes.signalr-auth.destination.headers.X-API-Key=my-api-key
    kete.routes.signalr-auth.destination.headers.X-Tenant-Id=tenant-123
    ```



## Features

- ✅ Fire-and-forget hub method invocation
- ✅ TLS/SSL support with mutual TLS (mTLS)
- ✅ OAuth 2.0 Client Credentials with token caching (external and internal modes)
- ✅ Access token authentication (Bearer)
- ✅ Custom headers (connection-level, sent during handshake)
- ✅ Dead connections are detected by the pool health check and replaced (the SignalR Java client has no auto-reconnect)
- ✅ Configurable connection and handshake timeout
- ✅ JSON message body passthrough



## Built-In Hub

This is SignalR as it comes with ASP.NET Core: the hub is a class in your own application. Set `url` to the address you gave to `MapHub`, and `hub-method` to the name of a method that takes one string:

```csharp
builder.Services.AddSignalR();
app.MapHub<EventsHub>("/events-hub");

public class EventsHub : Hub
{
    public Task SendEvent(string body) => Clients.All.SendAsync("KeycloakEvent", body);
}
```

```bash
kete.routes.signalr.destination.kind=signalr
kete.routes.signalr.destination.url=http://signalr-server:5000/events-hub
kete.routes.signalr.destination.hub-method=SendEvent
```

KETE does not wait for the method to finish, so an exception in it, or a method name that does not exist, is not noticed by KETE.



## Azure SignalR Service

Azure SignalR Service holds the client connections for you. What KETE needs depends on the service mode.

### Default Mode

Your application still owns the hub and calls `AddAzureSignalR()`. Set `url` to the hub address of **your application**, as with a built-in hub. The application sends KETE on to the Azure service, together with an access token for it, and your hub method receives the events. No `access-token` is needed for Azure; one that you set goes to your application.

```bash
kete.routes.signalr.destination.kind=signalr
kete.routes.signalr.destination.url=https://my-app.example.com/events-hub
kete.routes.signalr.destination.hub-method=SendEvent
```

### Serverless Mode

There is no hub application, so KETE connects to the service directly:

```bash
kete.routes.signalr.destination.kind=signalr
kete.routes.signalr.destination.url=https://my-signalr.service.signalr.net/client/?hub=events
kete.routes.signalr.destination.hub-method=SendEvent
kete.routes.signalr.destination.access-token=eyJhbGc...
```

- The address has the form `https://<name>.service.signalr.net/client/?hub=<hub>`. Without `/client/?hub=` the service answers `404`.
- The access token is a JWT signed with the access key of the service (`HS256`), with the address above as its audience (`aud`). KETE uses the token as it is and does not renew it. After it has expired, new connections are refused with `401`, so give it a long enough lifetime. The `oauth.*` properties cannot create this token.
- Nobody runs `hub-method` in this mode. The service forwards each event to the [upstream endpoint](https://learn.microsoft.com/en-us/azure/azure-signalr/concept-upstream) that you configure, for example an Azure Function with a SignalR trigger, and the function decides what to do with it. Without an upstream endpoint the events go nowhere, and KETE does not notice.

For local tests, the [Azure SignalR emulator](https://learn.microsoft.com/en-us/azure/azure-signalr/signalr-howto-emulator) supports the Serverless mode.



## Configuration Properties

### Required Properties

| Property | Description | Example |
|----------|-------------|---------|
| `destination.kind` | Must be `signalr` | `signalr` |
| `destination.url` | Full URL to the SignalR hub endpoint. For Azure see [Azure SignalR Service](#azure-signalr-service) | `http://server:5000/hub` |

### Optional Properties

| Property | Default | Description | Example |
|----------|---------|-------------|---------|
| `destination.hub-method` | `SendEvent` | Hub method name to invoke on the server | `BroadcastEvent` |
| `destination.timeout-seconds` | `10` | Handshake and connection timeout in seconds | `30` |
| `destination.access-token` | _(none)_ | Bearer access token for authentication | `eyJhbGc...` |
| `destination.pool.min-idle` | `1` | Minimum idle connections in pool | `5` |
| `destination.pool.max-idle` | `10` | Maximum idle connections in pool | `20` |
| `destination.pool.max-total` | `20` | Maximum total connections in pool | `50` |

### Custom Headers

Headers are configured under `destination.headers.<NAME>` and sent during the SignalR connection handshake. They are **not sent per-message** — the SignalR hub invocation only includes the message body.

Standard message headers (`eventkind`, `eventtype`, `contenttype`) are not included — the SignalR protocol does not support per-message metadata headers.

```bash
kete.routes.signalr.destination.headers.Authorization=Bearer my-token
kete.routes.signalr.destination.headers.X-Custom-Header=value
```

### Message Body

The event is sent as UTF-8 text. Use a text serializer: the output of a binary one (`avro`, `cbor`, `protobuf`, `smile`) is corrupted.

### Dynamic Hub Method (Templating)

The `hub-method` property supports template variables:

```bash
# Dynamic hub method per event type
kete.routes.signalr.destination.hub-method=Send${eventTypePascalCase}
# → SendLogin, SendLogout, SendRegister

# Dynamic hub method per realm
kete.routes.signalr.destination.hub-method=On${realmLowerCase}Event
# → OnmasterEvent, OnmyrealmEvent
```

Available variables: `${realmLowerCase}`, `${realmUpperCase}`, `${realmKebabCase}`, `${realmPascalCase}`, `${realmCamelCase}`, `${eventTypeLowerCase}`, `${eventTypeUpperCase}`, `${eventTypeKebabCase}`, `${eventTypePascalCase}`, `${eventTypeCamelCase}`, `${kindLowerCase}`, `${kindUpperCase}`, `${kindKebabCase}`, `${kindPascalCase}`, `${kindCamelCase}`, `${resourceTypeLowerCase}`, `${resourceTypeUpperCase}`, `${resourceTypeKebabCase}`, `${resourceTypePascalCase}`, `${resourceTypeCamelCase}`, `${operationTypeLowerCase}`, `${operationTypeUpperCase}`, `${operationTypeKebabCase}`, `${operationTypePascalCase}`, `${operationTypeCamelCase}`, `${resultLowerCase}`, `${resultUpperCase}`, `${resultKebabCase}`, `${resultPascalCase}`, `${resultCamelCase}`. The `${resourceType…}` and `${operationType…}` variables have a value only for admin events, see [Variables Without a Value](overview.md#variables-without-a-value)

### Authentication

#### Access Token

The simplest authentication method. The token is sent as a Bearer token during the SignalR handshake:

```bash
kete.routes.signalr.destination.access-token=eyJhbGciOiJIUzI1NiIs...
```

#### OAuth 2.0 Client Credentials

The SignalR destination supports OAuth 2.0 Client Credentials flow with automatic token management and caching.

##### External Mode (Default)

Use an external OAuth 2.0 authorization server:

| Property | Required | Default | Description |
|----------|----------|---------|-------------|
| `destination.oauth.enabled` | No | `false` | Enable OAuth 2.0 Client Credentials flow |
| `destination.oauth.mode` | No | `external` | OAuth mode: `external` or `internal` |
| `destination.oauth.token-url` | Yes* | - | OAuth token endpoint URL |
| `destination.oauth.client-id` | Yes* | - | OAuth client ID |
| `destination.oauth.client-secret` | Yes* | - | OAuth client secret |
| `destination.oauth.timeout-seconds` | No | `30` | Connect and read timeout in seconds for the token request; `0` means no limit |
| `destination.oauth.scope` | No | `""` | Requested OAuth scopes (space-separated) |

*Required when `oauth.enabled=true` and `oauth.mode=external`.

```bash
kete.routes.signalr.destination.oauth.enabled=true
kete.routes.signalr.destination.oauth.token-url=https://auth.example.com/oauth/token
kete.routes.signalr.destination.oauth.client-id=keycloak-client
kete.routes.signalr.destination.oauth.client-secret=secret
kete.routes.signalr.destination.oauth.scope=events:write
```

##### Internal Mode

Use the current Keycloak instance as the OAuth server. Automatically registers a service account client:

| Property | Required | Default | Description |
|----------|----------|---------|-------------|
| `destination.oauth.enabled` | Yes | `false` | Enable OAuth 2.0 |
| `destination.oauth.mode` | Yes | - | Must be `internal` |
| `destination.oauth.realm` | Yes | - | Realm that hosts the auto-registered client and issues the tokens |
| `destination.oauth.token-url` | No | `http://localhost:8080/realms/<realm>/protocol/openid-connect/token` | Token endpoint (override when Keycloak is not reachable on `localhost:8080`) |
| `destination.oauth.client-id` | No | `kete-oauth-client` | Override auto-generated client ID |
| `destination.oauth.client-secret` | No | Auto-generated | Provide the secret of an existing client; when set, KETE does not register a client and the client must already exist |
| `destination.oauth.timeout-seconds` | No | `30` | Connect and read timeout in seconds for the token request; `0` means no limit |
| `destination.oauth.scope` | No | `""` | Requested OAuth scopes |

!!! warning "Before you use internal mode"
    On Keycloak 26 the automatic registration does not work, so you have to create the client yourself, see [HTTP → Internal Mode](http.md#internal-mode). Exclude the `CLIENT_LOGIN*` events from the route, see [Token From the Same Keycloak](http.md#token-from-the-same-keycloak).

```bash
kete.routes.signalr.destination.oauth.enabled=true
kete.routes.signalr.destination.oauth.mode=internal
kete.routes.signalr.destination.oauth.realm=master
```

#### Custom Headers

For API key or other header-based authentication:

```bash
kete.routes.signalr.destination.headers.Authorization=Bearer my-token
kete.routes.signalr.destination.headers.X-API-Key=my-api-key
```

### TLS Properties

See [TLS & mTLS](overview.md#tls-mtls) for full details on TLS options.

| Property | Default | Description |
|----------|---------|-------------|
| `destination.tls.enabled` | `false` | Apply the `tls.*` settings below. The URL decides whether TLS is used: `https://` with TLS, `http://` without, whatever this is set to. When `false`, an `https://` URL uses the JVM's default trust store |
| `destination.tls.verify-hostname` | `false` | Verify the server's hostname against its certificate. Only read when `tls.enabled=true`; set it to `true` then, because the check is on without `tls.enabled` and off with it |
| `destination.tls.key-store.*` | - | Client certificate for mTLS |
| `destination.tls.trust-store.*` | - | CA certificates |



## Configuration Examples

### Example 1: Local ASP.NET Core Hub

```bash
kete.routes.local.destination.kind=signalr
kete.routes.local.destination.url=http://localhost:5000/events-hub
kete.routes.local.destination.hub-method=OnKeycloakEvent
```

### Example 2: Azure SignalR Service in Serverless Mode

```bash
kete.routes.azure.destination.kind=signalr
kete.routes.azure.destination.url=https://my-signalr.service.signalr.net/client/?hub=events
kete.routes.azure.destination.access-token=eyJhbGciOiJIUzI1NiIs...
kete.routes.azure.destination.hub-method=BroadcastEvent
kete.routes.azure.destination.timeout-seconds=15
```

### Example 3: Secure with mTLS

```bash
kete.routes.secure.destination.kind=signalr
kete.routes.secure.destination.url=https://signalr.internal.example.com/hub
kete.routes.secure.destination.hub-method=SendEvent
kete.routes.secure.destination.tls.enabled=true
kete.routes.secure.destination.tls.trust-store.loader.kind=pem-file-path
kete.routes.secure.destination.tls.trust-store.loader.path=/certs/ca.pem
kete.routes.secure.destination.tls.key-store.loader.kind=pkcs12-file-path
kete.routes.secure.destination.tls.key-store.loader.path=/certs/client.p12
kete.routes.secure.destination.tls.key-store.password=changeit
```



## Quick Starts

| Quickstart | Description |
|------------|-------------|
| [signalr](https://github.com/FortuneN/kete/tree/release/quick-starts/signalr/) | ASP.NET Core SignalR hub echo server |



## See Also

- [Serializers](../serializers/overview.md) — Configure event format (JSON, XML, etc.)
- [Matchers](../matchers/overview.md) — Filter which events are routed
- [Event Types](../event-types.md) — Available Keycloak event types
- [Certificate Loaders](../certificate-loaders/overview.md) — TLS certificate formats
