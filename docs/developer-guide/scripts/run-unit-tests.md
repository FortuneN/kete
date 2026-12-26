# run-unit-tests.ps1

Runs unit tests only.

## Usage

```powershell
.\run-unit-tests.ps1                  # in the language of your computer
.\run-unit-tests.ps1 -Locale tr-TR    # as on a computer that runs in Turkish
```

## What It Does

1. Sets working directory to project root
2. Runs `mvn clean test` with filter `-Dtest=io.github.fortunen.kete.unittests.**`
3. Uses `-Dsurefire.skipAfterFailureCount=1` to stop on first failure
4. With `-Locale`, checks in the test report that the language reached the tests
5. Reports pass/fail with duration

## Why Turkish

`"LOGIN".toLowerCase()` follows the rules of the server's language. In Turkish it gives `logın`, with a letter that no topic name, setting or matcher expects. The code must use `toLowerCase(Locale.ROOT)` and `toUpperCase(Locale.ROOT)`. The `Unit tests in Turkish` job of the Pull Request and Develop workflows finds the places that do not.

Keycloak itself does not start in Turkish (tried with 25.0.6 to 26.8.4: `No enum constant org.keycloak.theme.Theme.Type.ADMİN`), so no server is affected today. The run makes sure that KETE is not the next thing that breaks once Keycloak does.

## Maven Command

```
mvn clean test -Dtest=io.github.fortunen.kete.unittests.** -Dsurefire.skipAfterFailureCount=1 -q
```

## Exit Code

- `0` — all unit tests passed
- Non-zero — one or more tests failed, or the language given with `-Locale` did not reach them

## Prerequisites

- Java 21
- Maven
