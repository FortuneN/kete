# AWS SNS Destination

Stream Keycloak events to Amazon Simple Notification Service (SNS).

| Property | Value |
|----------|-------|
| **`destination.kind`** | `aws-sns` |
| **Protocol** | AWS SNS API (SDK) |



## Compatible Systems

| System | Notes |
|--------|-------|
| **Amazon SNS** | Fully managed pub/sub messaging service |
| **LocalStack** | Local development and testing |



## Example Configurations

=== "AWS Cloud"

    ```bash
    kete.routes.sns.destination.kind=aws-sns
    kete.routes.sns.destination.topic=keycloak-events
    kete.routes.sns.destination.region=us-east-1
    kete.routes.sns.destination.account-id=123456789012
    kete.routes.sns.destination.authentication-type=access-key
    kete.routes.sns.destination.access-key-id=AKIAIOSFODNN7EXAMPLE
    kete.routes.sns.destination.secret-access-key=wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY
    ```

=== "LocalStack Emulator"

    ```bash
    kete.routes.sns.destination.kind=aws-sns
    kete.routes.sns.destination.topic=keycloak-events
    kete.routes.sns.destination.region=us-east-1
    kete.routes.sns.destination.endpoint-url=http://localstack:4566
    ```

=== "FIFO Topic"

    ```bash
    kete.routes.sns.destination.kind=aws-sns
    kete.routes.sns.destination.topic=keycloak-events.fifo
    kete.routes.sns.destination.region=us-east-1
    kete.routes.sns.destination.account-id=123456789012
    kete.routes.sns.destination.message-group-id=keycloak
    kete.routes.sns.destination.authentication-type=default-credentials-chain
    ```



## Features

- AWS SNS SDK integration with the credential source selected by `authentication-type`
- Standard and FIFO topic support
- Topic name templating with variables
- Custom message attributes
- Optional message subject
- Message group ID and deduplication ID for FIFO topics
- LocalStack emulator support for local development
- Multiple authentication modes (access key, instance metadata, credentials file, environment variables, default chain, web identity token)
- TLS/mTLS support



## Configuration Properties

### Required Properties

| Property | Description | Example |
|----------|-------------|---------|
| `destination.kind` | Must be `aws-sns` | `aws-sns` |
| `destination.topic` | Topic name (supports templating) | `keycloak-events` |

### Optional Properties

| Property | Default | Description | Example |
|----------|---------|-------------|---------|
| `destination.region` | _(from env)_ | AWS region (falls back to `AWS_REGION` / `AWS_DEFAULT_REGION`) | `us-east-1` |
| `destination.account-id` | _(required for real AWS; `000000000000` when `endpoint-url` is set)_ | AWS account ID used to build the topic ARN. Set it for a VPC endpoint too: the default fits emulators only | `123456789012` |
| `destination.endpoint-url` | _(empty)_ | Custom endpoint URL (for LocalStack or VPC endpoints) | `http://localstack:4566` |
| `destination.authentication-type` | _(empty)_ | Authentication type (see [EventBridge Authentication](aws-eventbridge.md#authentication)) | `access-key` |
| `destination.access-key-id` | _(empty)_ | AWS access key ID (required when `authentication-type=access-key`) | `AKIAIOSFODNN7EXAMPLE` |
| `destination.secret-access-key` | _(empty)_ | AWS secret access key (required when `authentication-type=access-key`) | `wJalrXUtn...` |
| `destination.credentials-file-path` | _(empty)_ | Path to AWS credentials file | `/path/to/credentials` |
| `destination.credentials-file-text` | _(empty)_ | AWS credentials file content inline, with real line breaks | See [Credentials File](aws-eventbridge.md#credentials-file) |
| `destination.credentials-file-base64` | _(empty)_ | Base64-encoded AWS credentials file | `W2RlZmF1bHRd...` |
| `destination.credentials-profile` | _(`AWS_PROFILE` env var, else the SDK default profile)_ | Profile name within credentials file | `production` |
| `destination.timeout-seconds` | `10` | Limit in seconds for connecting, for each request and for the whole call. Within it the AWS SDK repeats a failed request on its own, before KETE's [retry](../retry.md) | `30` |
| `destination.content-encoding` | _(empty)_ | Compress the event payload (`gzip`, `deflate`) — see [Content Encodings](../content-encodings/overview.md). Needs `content-transfer-encoding=base64`: the body is sent as text, which would corrupt compressed bytes. | `gzip` |
| `destination.content-transfer-encoding` | _(empty)_ | Encode the event payload (`base64`) — see [Content Transfer Encodings](../content-transfer-encodings/overview.md). No attribute tells the receiver about either encoding; add one under `headers.*` if it needs to know | `base64` |
| `destination.subject` | _(empty)_ | SNS message subject (supports templating) | `KeycloakEvent` |
| `destination.message-group-id` | _(empty)_ | Message group ID (supports templating; required for `.fifo` topics, rejected for non-FIFO topics) | `keycloak` |
| `destination.message-deduplication-id` | _(empty)_ | Message deduplication ID for `.fifo` topics (supports templating). Usually left empty, see [FIFO Deduplication](#fifo-deduplication) | _(empty)_ |

### Dynamic Topic Name (Templating)

The `topic` property supports template variables:

```bash
kete.routes.sns.destination.topic=keycloak-events-${realmLowerCase}
```

Available variables: `${realmLowerCase}`, `${realmUpperCase}`, `${realmKebabCase}`, `${realmPascalCase}`, `${realmCamelCase}`, `${eventTypeLowerCase}`, `${eventTypeUpperCase}`, `${eventTypeKebabCase}`, `${eventTypePascalCase}`, `${eventTypeCamelCase}`, `${kindLowerCase}`, `${kindUpperCase}`, `${kindKebabCase}`, `${kindPascalCase}`, `${kindCamelCase}`, `${resourceTypeLowerCase}`, `${resourceTypeUpperCase}`, `${resourceTypeKebabCase}`, `${resourceTypePascalCase}`, `${resourceTypeCamelCase}`, `${operationTypeLowerCase}`, `${operationTypeUpperCase}`, `${operationTypeKebabCase}`, `${operationTypePascalCase}`, `${operationTypeCamelCase}`, `${resultLowerCase}`, `${resultUpperCase}`, `${resultKebabCase}`, `${resultPascalCase}`, `${resultCamelCase}`. The `${resourceType…}` and `${operationType…}` variables have a value only for admin events, see [Variables Without a Value](overview.md#variables-without-a-value)

### Custom Attributes

Custom message attributes can be added:

```bash
kete.routes.sns.destination.attributes.Source=keycloak
kete.routes.sns.destination.attributes.Environment=production
```

### Custom Headers

Custom headers are also included as SNS message attributes:

```bash
kete.routes.sns.destination.headers.X-Source=keycloak
kete.routes.sns.destination.headers.X-Environment=production
```

Both `attributes.*` and `headers.*` entries are sent as SNS message attributes. On key conflict, `headers.*` values take precedence. The standard `eventkind`, `eventtype` and `contenttype` attributes are always added and override any custom attribute with the same name.

### Message Body

The message body is text. Binary serializers (`avro`, `cbor`, `protobuf`, `smile`) and `content-encoding` therefore need `content-transfer-encoding=base64`; without it the body is corrupted.

### FIFO Order

KETE sends the events of a route at the same time, so a `.fifo` topic keeps the order in which the events reach AWS, not the order in which they happened. See [Delivery Semantics](../routes.md#delivery-semantics).

### FIFO Deduplication

AWS accepts but does not deliver a message whose deduplication ID it has seen in the last 5 minutes. No template variable is unique per event, so an ID such as `${eventTypeLowerCase}` would drop every `LOGIN` after the first one. Leave `message-deduplication-id` empty and turn on content-based deduplication on the topic.

### Authentication

Authentication is selected with `destination.authentication-type`; when it is not set, requests are sent with **anonymous** credentials (suitable only for emulators such as LocalStack). Use `default-credentials-chain` for the AWS SDK provider chain (environment, profile, instance/container roles). See [AWS EventBridge Authentication](aws-eventbridge.md#authentication) for the full list of authentication methods — they are identical across all AWS destinations.

At start-up and for every new pooled connection KETE lists the topics, so the identity needs `sns:ListTopics` as well as `sns:Publish`. The list is not compared with `topic`: a wrong name shows only when an event is sent.

### TLS Properties

See [TLS & mTLS](overview.md#tls-mtls) for full details on TLS options.

| Property | Default | Description |
|----------|---------|-------------|
| `destination.tls.enabled` | `false` | Apply the `tls.*` trust and key stores; the endpoint URL decides whether TLS is used |
| `destination.tls.key-store.*` | - | Client certificate for mTLS |
| `destination.tls.trust-store.*` | - | CA certificates |



## Configuration Examples

### Example 1: Production Setup

```bash
kete.routes.prod.destination.kind=aws-sns
kete.routes.prod.realm-matchers.realm=list:master
kete.routes.prod.event-matchers.filter=glob:*
kete.routes.prod.destination.topic=keycloak-events
kete.routes.prod.destination.region=us-east-1
kete.routes.prod.destination.account-id=123456789012
kete.routes.prod.destination.authentication-type=access-key
kete.routes.prod.destination.access-key-id=AKIAIOSFODNN7EXAMPLE
kete.routes.prod.destination.secret-access-key=wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY
```

### Example 2: FIFO Topic with Subject

```bash
kete.routes.fifo.destination.kind=aws-sns
kete.routes.fifo.destination.topic=keycloak-events.fifo
kete.routes.fifo.destination.region=us-east-1
kete.routes.fifo.destination.account-id=123456789012
kete.routes.fifo.destination.subject=KeycloakEvent
kete.routes.fifo.destination.message-group-id=keycloak
kete.routes.fifo.destination.authentication-type=default-credentials-chain
```

### Example 3: Local Development with LocalStack

```bash
kete.routes.local.destination.kind=aws-sns
kete.routes.local.realm-matchers.realm=list:master
kete.routes.local.destination.topic=keycloak-events
kete.routes.local.destination.region=us-east-1
kete.routes.local.destination.endpoint-url=http://localstack:4566
```



## Quick Starts

| Quick Start | Description |
|-------------|-------------|
| [aws-sns-emulator](https://github.com/FortuneN/kete/tree/release/quick-starts/aws-sns-emulator/) | LocalStack Emulator (local) |
| [aws-sns](https://github.com/FortuneN/kete/tree/release/quick-starts/aws-sns/) | Real AWS SNS |



## See Also

- [AWS SQS Destination](aws-sqs.md) — Message queuing
- [AWS Kinesis Destination](aws-kinesis.md) — Real-time data streaming
- [AWS EventBridge Destination](aws-eventbridge.md) — Serverless event routing
- [Serializers](../serializers/overview.md)
- [Matchers](../matchers/overview.md)
- [Event Types](../event-types.md)
- [Certificate Loaders](../certificate-loaders/overview.md)
