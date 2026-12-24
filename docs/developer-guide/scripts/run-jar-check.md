# run-jar-check.ps1

Verifies that the shaded `target/kete.jar` only ships classes under the relocation roots `kete/` and `io/github/fortunen/`, plus the two compression libraries that must keep their names, so that no bundled library can collide with a class on Keycloak's own classpath. It also verifies that the JAR carries an index of KETE's own classes.

## Usage

```powershell
mvn package -DskipTests
.\run-jar-check.ps1
.\run-jar-check.ps1 -JarPath target/kete.jar
```

## What It Checks

Every `.class` entry in the JAR must start with `kete/` (a relocated dependency) or `io/github/fortunen/` (KETE itself). Any other class root means a dependency package is missing from the `maven-shade-plugin` relocation list in `pom.xml`; the script prints each offending root with its class count.

The exceptions are `com/github/luben/zstd/` and `org/xerial/snappy/`, used by Kafka's `zstd` and `snappy` compression. Their native libraries look the classes up by name, so both must be present under exactly these names.

`META-INF/jandex.idx` must exist, use format version 11 and cover KETE's own classes. See [Class Index](../development.md#class-index) for why.

On Linux and macOS, other users must be able to read the JAR, because Keycloak does not run as the user who built it.

## Where It Runs

- `run-on-release-push.ps1` runs it right after packaging the versioned JAR (step 2) and fails the release when it reports offenders.
- The `validate` job of the pull-request and develop workflows runs it on every change, and so do `run-on-pull-request-push.ps1` and `run-on-develop-push.ps1`.

## Exit Code

- `0` — every class is under a relocation root and the class index is correct
- `1` — the JAR is missing, ships unrelocated classes, lacks one of the two compression libraries, has no correct class index, or cannot be read by other users

## Prerequisites

- PowerShell 7+
- A built `target/kete.jar`
