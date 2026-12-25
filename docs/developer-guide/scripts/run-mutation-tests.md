# run-mutation-tests.ps1

Measures how much the **unit tests** notice. [pitest](https://pitest.org/) puts small faults into the compiled classes (a negated condition, a removed call, a changed return value), runs the unit tests that reach the changed line, and records whether one of them fails. Integration and end-to-end tests are never run.

Line coverage says that a line was run. Mutation coverage says that a test would fail if the line were wrong.

## Usage

```powershell
.\run-mutation-tests.ps1                                        # all classes
.\run-mutation-tests.ps1 -Classes TlsMaterial,utils.*           # only these classes, for work on their tests
.\run-mutation-tests.ps1 -Threads 4                             # default: the number of processors
.\run-mutation-tests.ps1 -Enforce                               # fail below mutation.minimum from pom.xml
.\run-mutation-tests.ps1 -BadgePath site/mutation-badge.json
```

`-Classes` takes the ends of class names below `io.github.fortunen.kete`; `*` stands for any text.

## What It Does

1. Compiles the classes and the tests and runs `pitest-maven:mutationCoverage` (configured in `pom.xml`).
2. Prints how many faults were injected, noticed, not noticed, and placed in code that no unit test runs. In GitHub Actions the same table goes into the job summary.
3. Writes `mutation-badge.json` (the [shields.io endpoint](https://shields.io/badges/endpoint-badge) format the README badge reads) with the colours of [`run-coverage-badge.ps1`](run-coverage-badge.md). A run with `-Classes` writes no badge.

The score is the share of all injected faults that the unit tests noticed, including the faults in code that no unit test runs.

## Reading the Report

`target/pit-reports/index.html` shows every class with its injected faults line by line:

| Status | Meaning |
|--------|---------|
| `KILLED` | A unit test failed: the fault was noticed |
| `TIMED_OUT` | The fault made the code hang: counted as noticed |
| `SURVIVED` | Unit tests ran the line, but none failed: an assertion is missing |
| `NO_COVERAGE` | No unit test runs the line |

Some faults change nothing that a test could see, for example a removed call to a logger. They stay in the report as `SURVIVED`, so 100% is not the goal.

## Where It Runs

- The `Mutation tests (unit tests only)` job of the Pull Request and Develop workflows starts after the unit tests, runs it with `-Enforce` and keeps the report as the `mutation-report` artifact for 7 days.
- The Develop workflow uploads `mutation-badge.json` as the `mutation-badge` artifact, which the release publishes with the documentation site.
- The local pipeline scripts do not call it, because it keeps every processor busy for several minutes (about 9 on the four processors of a GitHub runner).

## Exit Code

- `0` — finished, and with `-Enforce` the minimum was reached
- `1` — pitest failed (it needs all unit tests to pass first), or with `-Enforce` the score is below `mutation.minimum`

## Prerequisites

- PowerShell 7+, Java 21, Maven
