# Copilot Instructions for KETE

## Before Starting Work

1. **Review the codebase** - Familiarize yourself with both the core source code (`src/main/java`) and test code (`src/test/java`) to understand the project structure, patterns, and conventions.

2. **Read the test patterns document** - Always read [docs/developer-guide/test-patterns-and-conventions.md](../docs/developer-guide/test-patterns-and-conventions.md) before writing or modifying tests to ensure consistency.

3. **Follow existing conventions** - All code updates must follow conventions already prevalent in the codebase. Study existing patterns before making changes.

4. **Discussion mode** - When the user says "let's discuss", engage in discussion only until they say "let's apply", "execute", "do", or similar action words. Do not make changes during discussion.

5. **Ask questions, don't assume** - When requirements are unclear or ambiguous, ask clarifying questions rather than making assumptions.

6. **Use internet resources, don't assume** - When required actions are unclear or ambiguous, ask consult relevant product/plugin/tool/platform/e.t.c documentation or other internet resources rather than making assumptions.

7. use var as much as possible

8. Validation tools as much as possible

9. ALWAYS commit before and after making changes [COMPILE AND RUN BEFORE COMMIT], with clear commit messages describing the change and its purpose. This ensures a clear history of changes and allows for easy rollback if needed and no destruction for progress.

10. Do not use Git for any other reason other than for (9). Strictly no other exceptions

11. Always remove unused imports and code, and fix any warnings before committing. This ensures a clean codebase and reduces technical debt.

12. No javadocs - remove all you find and generate any

13. No new info logs - dont remove exusting, dont generate any (low nopise philosphy, only log the unexpected, not the expected, and that excludes info logs for expected operations)

## Code Style Rules

14. **No fully-qualified class names inline** — Always use import statements. Write `new MqttClient(...)` not `new org.eclipse.paho.client.mqttv3.MqttClient(...)`. The only exception is when two classes share the same simple name and disambiguation is required.

15. **No Testcontainers `waitingFor()` or `withStartupTimeout()`** — Never use Testcontainers' built-in wait strategies. Use Awaitility-based readiness probes (`await().atMost(...).until(...)`) with the appropriate readiness check hierarchy (see below).

16. **Container readiness check hierarchy** — When checking if a container is ready, use the highest-level client available:
    1. **SDK/native client** (best) — e.g. `MqttClient.connect()`, `AdminClient.describeCluster()`, `EventHubClientBuilder.buildConsumerClient().getPartitionIds()`
    2. **HTTP client** (second) — e.g. `HttpClient.send(GET /health)` for services with HTTP endpoints
    3. **Socket** (last resort only) — `new Socket(host, port)` — only when no higher-level option exists (e.g. nginx TLS proxies, generic port checks)

17. **No redundant `kete.enabled=true`** — The `enabled` property defaults to `true`. Never set it in tests unless you're explicitly testing the disabled (`false`) case.

18. **Container `.start()` before `.getMappedPort()`** — When manually managing container lifecycle (not using `@Container`), always call `.start()` before accessing mapped ports. An unstarted container has no port mappings.

19. **Initialize before send** — In integration tests, always call `destination.initialize()` before `destination.send()`. Initialization opens the connection and catches configuration errors early.

20. When you run container-based/involved tests, **always** monitor the docker output in real time as tests execute. Do not wait until things hang and timeouts occur. This allows for faster feedback and quicker debugging when failures occur.

21. Verify claims/recommendations/statements of fact/e.t.c from subagents. Do not take claims at face value without verification.

## During Long-Running Operations

### Real-Time Progress Reporting for Tests

When running tests or any long-running terminal operations:

- **Poll terminal output regularly** while tests execute
- **Report results per test class** as they complete (e.g., "✅ MyTests: 15 tests, 0 failures")
- **Track pass/fail status progressively** - don't wait until the end
- **Highlight any failures immediately** when they occur
- **Provide a final summary** with total test count, failures, errors, and duration

This applies to:
- `mvn test` runs
- `mvn verify` runs
- Any test execution via IDE or command line
- Build operations that take more than a few seconds

## Project Context

- **Language**: Java 21
- **Build Tool**: Maven
- **Testing**: JUnit 6 with Testcontainers
- **Purpose**: Keycloak event listener that forwards events to various destinations (Kafka, MQTT, AMQP, HTTP, etc.)

### Dependency Shading (CRITICAL)

**MANDATORY RULE**: All runtime dependencies (non-`provided`, non-`test` scope) MUST be shade-relocated in `pom.xml`. The one exception is `com.github.luben.zstd` and `org.xerial.snappy`: their native libraries look the classes up by name, so relocated copies fail with `UnsatisfiedLinkError`.

**WHY**: 
- Keycloak bundles many libraries internally (Guava, Jackson, Netty, Apache Commons)
- Different Keycloak versions use different library versions (e.g., 25.0.6 vs 26.0.0)
- Without shading: `NoSuchMethodError`, `ClassNotFoundException`, version conflicts
- With shading: Extension works across Keycloak 25.x → 26.x+ without recompilation

**WHAT TO SHADE**: Every dependency without `<scope>provided</scope>` or `<scope>test</scope>`

**NEVER**: Remove relocations from the Maven Shade Plugin configuration without understanding multi-version Keycloak compatibility impact.

### Destination Unit Tests (CRITICAL)

**MANDATORY RULE**: Destination unit tests under `unittests/destinations/<destination>/` are **STRICTLY ZERO IO**. No containers, no servers, no server processes, no network connections, no Docker, no Testcontainers, no MockWebServer, no WireMock — nothing that performs any form of IO whatsoever.

These tests work by:

1. Creating the real `Destination` instance (e.g., `new NatsDestination()`)
2. Injecting a **mock transport client** via the Lombok-generated setter (e.g., `destination.setConnection(mock(Connection.class))`)
3. Setting fields directly to skip `doInitialize()` (which would attempt real IO)
4. Calling `send(message)` and verifying the mock client received the correct API calls (correct topic/subject, headers, payload)

**Test files per destination:**

- `sendTests.java` — tests `send()` → `doSend()` (message building, headers, template substitution, payload encoding)
- `closeTests.java` — tests `close()` → `doClose()` (verifies client cleanup on mocks)
- `isHealthyTests.java` — tests `isHealthy()`
- `initializeTests.java` — tests `initialize()` up to the point where it would connect

**NEVER** in these tests: start a container, open a socket, make an HTTP call, connect to a broker, or perform any operation that requires a running external process.

**SCOPE**: This rule applies exclusively to tests under `package io.github.fortunen.kete.unittests.destinations`. Integration tests (`integrationtests/`) and E2E tests (`endtoendtests/`) are governed by the Integration & E2E Test Policy below.

### Integration & E2E Test Policy (CRITICAL)

**MANDATORY RULE**: Tests requiring containers or external services are **expensive**. Strict limits apply per destination:

- **Integration tests**: **3 send tests** per destination (the existing exceptions are listed in `docs/developer-guide/integration-tests.md`; do not add others without a protocol reason):
  1. `shouldSend_NonTls` — plain text connection
  2. `shouldSend_Tls` — TLS (server auth only, client trusts server)
  3. `shouldSend_mTls` — mutual TLS (both client and server authenticate)

- **E2E tests**: Exactly **1 test** per destination

- **No other integration test files**: No `closeTests` or extra send tests, and `initializeTests` only where [Integration Tests](../docs/developer-guide/integration-tests.md) lists it. Otherwise only `TestBase.java` + `sendTests.java`, plus `isHealthyTests.java` (broker-outage resilience) for destinations that expose a connection-state probe.

- **Real emulator over mocks**: If a real emulator or official emulator image exists for a destination (e.g., Azurite for Azure Storage Queue, `google/cloud-sdk:emulators` for GCP Pub/Sub), integration and E2E tests MUST use it. MockWebServer is only acceptable when the destination has no emulator concept (e.g., HTTP webhooks where MockWebServer IS the target server, not a stand-in). Testing against mocks validates your assumptions; testing against real emulators validates reality.

- **Nginx TLS proxy for emulators**: Most emulators do not support TLS/mTLS natively. This is not a reason to skip TLS/mTLS tests or fall back to MockWebServer. Instead, place an `nginx:1.27-alpine` reverse proxy in front of the emulator on a shared Docker network. Nginx terminates TLS (and optionally requires client certificates for mTLS), then proxies plain HTTP to the emulator. This way all 3 tests (NonTls, TLS, mTLS) run against the real emulator protocol, with nginx handling only the transport layer. The NonTls test connects directly to the emulator; TLS and mTLS tests connect through nginx.

- **Verification via emulator APIs**: After sending a message, verify delivery by reading it back from the emulator using its native API (e.g., Azurite REST peek, Pub/Sub subscription pull, Redis XRANGE). Do NOT rely on MockWebServer request recording. The test must prove the message actually arrived at the destination system.

**REFERENCE PATTERNS**: See `integrationtests/azurestoragequeuedestination/` (Azurite with its own TLS) and `integrationtests/gcppubsubdestination/` (GCP Pub/Sub emulator + nginx) for the canonical emulator-based implementation. See `integrationtests/httpdestination/` for the canonical MockWebServer implementation (where MockWebServer is the actual target, not a substitute).

### Destination Isolation (CRITICAL)

**MANDATORY RULE**: No destination may force architectural changes beyond its own boundaries. The shared architecture (base classes, pipeline, serializers, matchers, pooling, DI, config loading, etc.) exists to serve all destinations equally. If a destination's requirements cannot be met within its own package — its `Destination.java`, `DestinationConfig.java`, and any destination-specific utility classes — then that destination is not supported. We would sooner drop a destination than allow it to pollute the shared architecture.

- **No shared class modifications to accommodate a single destination.** A destination-specific concern stays in destination-specific code.
- **No "if destination is X" branches in shared code.** If you find yourself writing conditional logic in a base class for one destination's quirk, the design is wrong.
- **Utility classes shared between related destinations are fine** (e.g., a signing utility shared between two destinations from the same vendor), but they live in `utils/` and have zero knowledge of the destination classes that call them.
- **This applies to all layers:** source code, config validation, serialization, test infrastructure, documentation tooling.

### Destination Shape (CRITICAL)

**MANDATORY RULE**: Destinations and their configs say *what* happens; the *how* lives in `utils/XxxUtils`. `docs/developer-guide/extending.md` shows the three classes, `postgresql-notify` is the smallest real example.

- **`XxxDestinationConfig`**: one line per setting that reads, trims and checks it (`port = ValidationUtils.requireValidPort(configuration.getInt(PORT, DEFAULT_PORT), PORT);`), then the precomputed fields. No label comments such as `// port`: a comment gives a reason or a fact that the code does not show.
- **`XxxDestination`**: only the fields, `doInitialize()`, `isHealthy()`, `doSend()` and `doClose()`. Every client is kept in its field before the next step that can fail, because `doClose()` runs after a failed `doInitialize()`.
- **`XxxUtils`**: small static methods, records for settings, no knowledge of destination classes. Every public method has its own direct unit tests, and `run-mutation-tests.ps1 -Classes XxxUtils` finds nothing that they miss.
- **Settings that destinations of one vendor share** (AWS, Azure, Google Cloud) are read and checked in `AwsUtils`, `AzureUtils` and `GcpUtils`.

### Destination Documentation (CRITICAL)

**MANDATORY RULE**: Every destination MUST have a documentation page at `docs/user-guide/destinations/<kind>.md` that follows the **exact section order** below. Study existing pages (e.g., `kafka.md`, `http.md`, `pulsar.md`) before writing.

**Required sections in strict order:**

1. **Title** — `# <Name> Destination`
2. **One-liner** — "Stream Keycloak events to <system>."
3. **Kind/Protocol table** — 2-row table: `destination.kind` value + Protocol name
4. **`## Compatible Systems`** — Table of compatible brokers/services with notes
5. **`## Example Configurations`** — Tabbed examples using `=== "Tab Name"` syntax (minimum 2 tabs)
6. **`## Features`** — Bullet list of capabilities
7. **`## Configuration Properties`** — Subsections in order:
   - `### Required Properties` — table
   - `### Optional Properties` — table with defaults
   - `### Dynamic <thing> (Templating)` — if destination supports templating (topic, subject, URL, etc.)
   - `### Custom Headers` — if applicable
   - `### Authentication` — if destination has auth (sub-sections per auth method)
   - `### TLS Properties` — reference to `overview.md#tls-mtls` plus destination-specific notes
8. **`## Configuration Examples`** — Numbered examples (`### Example 1: <Title>`, `### Example 2: <Title>`, etc.)
9. **`## Quick Starts`** — Table linking to quickstart folders
10. **`## See Also`** — Links to Serializers, Matchers, Event Types, Certificate Loaders

**When adding a new destination, also update:**

- `mkdocs.yml` nav → add entry under `Destinations:` (alphabetical among peers, after existing entries)
- `docs/user-guide/destinations/overview.md` → Available Destinations table, Cloud Services Compatibility table (if cloud), Message Headers table, Quick Examples section
- `docs/user-guide/destinations/support-matrix.md` → Quick Reference Matrix (add column + row), "By Destination" section, Decision Guide tree, Performance Considerations table, Available Quickstarts table

**REFERENCE PAGES**: `kafka.md` (complex, many examples), `http.md` (OAuth, headers), `pulsar.md` (auth methods, batching), `zeromq.md` (limitations section pattern)
