# run-end-to-end-tests.ps1

Runs end-to-end tests only. These tests use Testcontainers to spin up Keycloak with the extension installed alongside a destination container, then trigger real events.

## Usage

```powershell
.\run-end-to-end-tests.ps1
```

## What It Does

1. Sets working directory to project root
2. Runs `mvn clean test` with filter `-Dtest=io.github.fortunen.kete.endtoendtests.**`
3. Uses `-Dsurefire.skipAfterFailureCount=1` to stop on first failure
4. Reports pass/fail with duration

## Maven Command

```
mvn clean test -Dtest=io.github.fortunen.kete.endtoendtests.** -Dsurefire.skipAfterFailureCount=1 -q
```

The test base class builds the shaded `target/kete.jar` itself (`mvn package -DskipTests`, about a minute) before the first container starts. The suite runs against `quay.io/keycloak/keycloak:26.0.0` by default; add `-Dkeycloak.version=26.7.2` to the Maven command to run it against another Keycloak release.

## Coverage

KETE runs inside the Keycloak container here, out of reach of the JaCoCo agent of the Maven run. `MeasuredKeycloakContainer` therefore copies the same agent into the container and collects its data when the container stops, in `target/jacoco-keycloak.exec`. [`run-coverage-badge.ps1`](run-coverage-badge.md) counts that file too.

## Exit Code

- `0` — all end-to-end tests passed
- Non-zero — one or more tests failed

## Prerequisites

- Java 21
- Maven
- Docker Desktop (Testcontainers launches containers automatically)
