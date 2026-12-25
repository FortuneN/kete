# run-coverage-badge.ps1

Merges one or more JaCoCo execution files, writes the coverage report to `target/site/jacoco/` and produces `coverage-badge.json` (the [shields.io endpoint](https://shields.io/badges/endpoint-badge) format the README badge reads).

## Usage

```powershell
.\run-coverage-badge.ps1                                                        # target/jacoco.exec and target/jacoco-keycloak.exec
.\run-coverage-badge.ps1 -Enforce                                               # fail below coverage.minimum from pom.xml
.\run-coverage-badge.ps1 -ExecFiles coverage/unit/jacoco.exec,coverage/integration/jacoco.exec,coverage/e2e/jacoco.exec
.\run-coverage-badge.ps1 -BadgePath site/coverage-badge.json
.\run-coverage-badge.ps1 -JacocoVersion 0.8.16                                   # default: jacoco.version from pom.xml
```

## What It Does

1. Downloads the JaCoCo command-line tool once (`org.jacoco:org.jacoco.cli:nodeps` into `target/`) and compiles the sources if `target/classes` is missing.
2. Names every given file that does not exist, because its coverage is missing from the result; with `-Enforce` it stops there.
3. Prints the line coverage of each execution file by itself.
4. Merges the execution files (`jacoco merge`) when more than one is given — this is how the CI shards (unit, integration, end-to-end) are combined into one number.
5. Generates the CSV, HTML and XML report (`jacoco report`).
6. Sums `LINE_COVERED` / `LINE_MISSED` from the CSV and writes the badge JSON with the colour thresholds below. In GitHub Actions the numbers also go into the job summary.

| Coverage | Color |
|----------|-------|
| ≥ 80% | `brightgreen` |
| ≥ 60% | `green` |
| ≥ 40% | `yellow` |
| < 40% | `red` |

## What Is Counted

| File | Written by | Contains |
|------|------------|----------|
| `target/jacoco.exec` | the JaCoCo agent of the Maven test run | KETE code run by unit and integration tests, and by the test side of end-to-end tests |
| `target/jacoco-keycloak.exec` | `MeasuredKeycloakContainer` (end-to-end tests) | KETE code run inside the Keycloak container, from the shaded `kete.jar` |

The classes that `protoc` generates from `schemas/protobuf` are not compiled into KETE (it uses only the descriptor set), so they are not counted either.

## Where It Runs

- `run-on-develop-push.ps1` calls it after the sequential local run with `-Enforce`.
- The Develop workflow's final `Build & Test` job calls it with `-Enforce` and the shard files downloaded as artifacts, then uploads `coverage-badge.json` as the `coverage-badge` artifact that the release publishes with the documentation site.
- The Pull Request workflow's final `Build & Test` job makes the same check without publishing the badge.

## Exit Code

- `0` — badge written, and with `-Enforce` the minimum was reached
- `1` — no execution file found (with `-Enforce`: one is missing), the JaCoCo CLI, compile, merge or report step failed, or with `-Enforce` the coverage is below `coverage.minimum`

## Prerequisites

- PowerShell 7+, Java 21, Maven
