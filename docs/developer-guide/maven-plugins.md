# Maven Plugins Configuration

Maven plugins used in the build.



## Plugins

| Plugin | Version | Purpose |
|--------|---------|---------|
| os-maven-plugin | 1.7.1 | Build extension; detects the OS classifier used to select the `protoc` binary |
| maven-compiler-plugin | 3.16.0 | Compiles Java 21 source with Lombok; leaves out the `io.github.fortunen.kete.events` classes that `protoc` generates, because KETE does not use them. Main sources are compiled with `-Xlint:all,-processing` and `-Werror`, so every warning breaks the build |
| maven-enforcer-plugin | 3.7.0 | Enforces Maven 3.9.0+ and Java 21+ |
| protobuf-maven-plugin | 0.6.1 | Compiles `schemas/protobuf/*.proto` with protoc 4.37.1 (`protobuf.version`, the same version as the `protobuf-java` runtime) into the descriptor set `target/classes/schemas/protobuf/protobuf.desc` (the Java classes it also generates are not compiled) |
| maven-surefire-plugin | 3.7.0 | Runs tests (all categories; scripts filter with `-Dtest`) |
| jacoco-maven-plugin | 0.8.16 | Generates coverage reports (XML, CSV, HTML) |
| pitest-maven | 1.31.1 | Mutation coverage of the unit tests (with pitest-junit5-plugin 1.2.3); not bound to a phase, run by `run-mutation-tests.ps1` |
| maven-shade-plugin | 3.6.2 | Creates the relocated uber-JAR |
| jandex-maven-plugin | 3.6.1 | Adds an index of KETE's own classes to `kete.jar`, so that Keycloak does not index the bundled libraries at start-up |
| maven-antrun-plugin | 3.2.0 | Makes `kete.jar` readable by all users (`chmod 644`) |

`schemas/avro/*.avsc` are packaged as resources under `schemas/avro/` and loaded at runtime by the Avro serializer.



## Test Directories

The build uses the standard Maven test directory structure:

- `src/test/java` - Test source code
- `src/test/resources` - Test resources



## Uber-JAR

The `maven-shade-plugin` creates a single JAR (`kete.jar`) containing all dependencies, relocated under `kete.*` (107 relocations; `com.github.luben.zstd` and `org.xerial.snappy` keep their names, because their native libraries look the classes up by name). Transformers: `ServicesResourceTransformer` (merges `META-INF/services`), `ManifestResourceTransformer` (Implementation-Title/Version, Build-Timestamp, Build-Jdk), `ApacheLicenseResourceTransformer` and `ApacheNoticeResourceTransformer`. Filters strip `module-info.class`, signature files and `META-INF/maven/**` from dependencies.



## Coverage Reports

After running tests, coverage reports are generated at `target/site/jacoco/` (`index.html`, `jacoco.xml`, `jacoco.csv` — the CSV feeds the README coverage badge). Mutation reports of [`run-mutation-tests.ps1`](scripts/run-mutation-tests.md) are at `target/pit-reports/`.



## Build Lifecycle

```mermaid
flowchart TD
    subgraph V["1. validate"]
        V1["maven-enforcer-plugin"]
    end

    subgraph I["2. initialize"]
        I1["os-maven-plugin:detect"]
        I2["jacoco:prepare-agent"]
    end

    subgraph G["3. generate-sources"]
        G1["protobuf:compile → protobuf.desc"]
    end

    subgraph C["4. compile"]
        C1["maven-compiler-plugin"]
    end

    subgraph T["5. test"]
        T1["maven-surefire-plugin"]
        T2["jacoco:report"]
        T1 --> T2
    end

    subgraph P["6. package"]
        P1["maven-shade-plugin"]
        P2["jandex-maven-plugin"]
        P3["maven-antrun-plugin (chmod)"]
        P1 --> P2 --> P3
    end

    V --> I --> G --> C --> T --> P
```
