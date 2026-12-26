# Configuration

KETE reads its configuration from the **environment variables** of the Keycloak process. Every setting is an environment variable whose name is the dotted property key (for example `kete.routes.myroute.destination.kind`) and whose value is the setting value.

!!! note "Keycloak SPI options are not read"
    Keycloak exposes provider options to the extension as `kc.spi-events-listener-kete-…` keys in dash-case. KETE looks for dotted `kete.*` keys, so options placed in `keycloak.conf`, passed as `--spi-events-listener-kete-…` CLI flags or as `-D` system properties are **not** picked up. Use environment variables (or a container/orchestrator secret/config map that becomes an environment variable).

## Environment Variables

Names contain dots and hyphens, so set them with a tool that accepts arbitrary variable names — Docker/Compose `environment:`, Kubernetes `env:`/`envFrom:`, or `env 'name=value' kc.sh start` (also inside a systemd `ExecStart=`, see [Bare Metal](deployments/bare-metal.md#systemd-service-configuration)). Plain `export name=value` is rejected by POSIX shells because of the dots, and systemd's own `Environment=` ignores such names.

Docker Compose replaces `${…}` in its files itself. Write KETE's [template variables](destinations/overview.md#template-variables) with two dollar signs there, for example `$${realmLowerCase}`; otherwise they end up empty. A `$` before a letter, for example in a password, needs doubling for the same reason: Compose turns `pa$word` into `pa`. A `$` at the end, as in `regex:^LOGIN$`, can stay as it is.

```bash
kete.enabled=true
kete.metrics.enabled=true
kete.routes.myroute.destination.kind=kafka
kete.routes.myroute.destination.bootstrap.servers=kafka:9092
kete.routes.myroute.destination.topic=keycloak-events
```

Values are trimmed of surrounding whitespace. Unknown keys are ignored. Kinds and matcher prefixes are written in lower case: `JSON`, `HTTP` or `GLOB:` are not found. A route name must not contain a dot.

## Values From Other Environment Variables

A value can take text from another environment variable of the Keycloak process with `${env:NAME}`, for example when your platform already provides a password under its own name:

```bash
kete.routes.myroute.destination.password=${env:BROKER_PASSWORD}
```

- If the variable does not exist, the text `${env:BROKER_PASSWORD}` stays in the value.
- In a Docker Compose file write `$${env:BROKER_PASSWORD}`, with two dollar signs.
- The [Kafka](destinations/kafka.md) destination hands its client settings to the Kafka client unchanged, for example `topic` and `sasl.jaas.config`. `${env:…}` does not work in them.
- `${sys:NAME}` (Java system property) and `${date:FORMAT}` work as well. All of them are read once, when Keycloak starts.
- Only settings are replaced, never the content of an event: a user who types `${env:BROKER_PASSWORD}` as a username does not get the password.

## Configuration Pattern

All settings follow this pattern:

```
kete.<setting>=<value>
kete.routes.<route-name>.<setting>=<value>
```

## Global Settings

| Property | Default | Description |
|----------|---------|-------------|
| `kete.enabled` | `true` | Master switch for KETE |
| `kete.metrics.enabled` | `false` | Enable metrics at `/metrics` endpoint |
| `kete.support-the-project-message` | `true` | Show support/sponsorship message in Keycloak logs on startup |

!!! note "Restart Required"
    Configuration changes require a **Keycloak restart**. There is no hot-reload.

## Best Practice

Keep one environment-variable set per deployment (dev, staging, production) — for example a Compose `env_file`, a Kubernetes ConfigMap plus Secret, or the `env` arguments of a systemd unit — and change only the values that differ between environments.
