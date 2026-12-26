# Observability

KETE provides opt-in metrics and always-on logging.

## Metrics

KETE registers its meters with Keycloak's Micrometer registry. Two switches are needed: Keycloak's own metrics (`--metrics-enabled=true` / `KC_METRICS_ENABLED=true`, exposed on the management port `9000` at `/metrics`) and KETE's:

```bash
kete.metrics.enabled=true
```

### Available Metrics

| Metric | Labels | Description |
|--------|--------|-------------|
| `kete.events.forwarded.total` | route, event_type, realm | Events successfully sent |
| `kete.events.failed.total` | route, event_type, realm, error_type | Events that failed |
| `kete.events.serialization.failed.total` | serializer, event_type, realm, error_type | Events that could not be serialized (never reach a destination) |
| `kete.forward.duration.seconds` | route | Time to deliver an event, from the first attempt to the last, including retries, the pauses between them and waiting for a pooled client. Only successful deliveries are counted |
| `kete.retries.total` | route | Delivery attempts that were retried |
| `kete.pool.wait.seconds` | route | Time spent waiting for a pooled destination client |
| `kete.events.inflight` | route | Events currently being delivered by the route |
| `kete.routes.active` | — | Number of active routes |
| `kete.routes.failed` | — | Routes not delivering: destinations still being retried in the background plus routes with invalid destination settings |
| `kete.pool.idle` | route | Idle connections in pool |
| `kete.pool.active` | route | Active connections in pool |
| `kete.pool.total` | route | Maximum pool size |

At `/metrics` the dots become underscores, for example `kete_events_forwarded_total`.

### Prometheus Example

```yaml
scrape_configs:
  - job_name: 'keycloak'
    static_configs:
      - targets: ['keycloak:9000']
    metrics_path: '/metrics'
```

`serializer` is the class name of the serializer, for example `JsonSerializer`. `error_type` is the simple class name of the exception that failed the delivery (for example `IOException` or `ConnectException`).

## Logging

KETE logs lifecycle events at INFO level (always enabled):

```
INFO  kete (1.0.0) initializing
INFO  kete Route 'my-route' initialized: destination=kafka, serializer=json, realmMatchers=1, eventMatchers=2
INFO  kete initialized
...
INFO  kete closing
INFO  kete closed
```

Messages worth alerting on (all `WARN`):

| Message | Meaning |
|---------|---------|
| `Failed to initialize route : <name>` | The route's destination settings are invalid (dropped) or its destination is unreachable (`(will retry in the background)` — retried at 30 s, then doubling up to 5 min, until it comes up) |
| `Failed to initialize route : <name> (will retry)` | A later attempt in the background failed as well |
| `Failed to send <type> : <id> : to route : <name>` | Delivery failed after all retry attempts; the event is dropped |
| `Failed to serialize <type> : <id> : with <serializer>` | The event could not be serialized and reached none of the routes that use this serializer |
| `event executor did not terminate gracefully within 30 seconds` | Shutdown timed out waiting for in-flight deliveries |

The two messages about an event are logged at most once per minute per route or serializer, together with the number of failures left out. Use the metrics to count failures.

`INFO kete (<version>) disabled` is logged when `kete.enabled=false`. A support/sponsorship banner is logged at start-up unless `kete.support-the-project-message=false`.

Use Keycloak's own log level setting to adjust KETE's log level:

```bash
KC_LOG_LEVEL=info,io.github.fortunen.kete:debug
```
