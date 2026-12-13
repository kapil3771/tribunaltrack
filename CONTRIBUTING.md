# Contributing to TribunalTrack

## Continuous integration (OPS-001)

CI is defined in [`.github/workflows/ci.yml`](.github/workflows/ci.yml). It runs on
every pull request targeting `main`, every push to `main`, and on manual dispatch.

A change must not be merged while CI is red: every step exits non-zero on failure and
fails the job, so a failing compile, test, or migration check blocks the merge.

The pipeline does the following:

1. Checks out the repository.
2. Installs the JDK 17 (Temurin) toolchain required by `build.gradle`.
3. Configures Gradle through the repository wrapper (`gradlew`, Gradle 9.5.1) with
   dependency caching.
4. Confirms a Docker daemon is available (required by Testcontainers).
5. Compiles production and test sources: `./gradlew compileJava compileTestJava`.
6. Runs the full automated test suite, including the PostgreSQL 16 Testcontainers
   integration tests: `./gradlew test`.
7. Independently verifies that the Flyway migration integration tests genuinely ran
   and passed: a clean `V1`–`V19` apply (`FlywayMigrationIT`) and the `V17` → latest
   upgrade path (`FlywayUpgradePathIT`). This guard fails the job if either test is
   missing or skipped, so migration coverage cannot silently disappear.

No production credentials or real PII are used in CI. The integration tests start
their own `postgres:16-alpine` containers and supply synthetic configuration
(Testcontainers datasource, `classpath:keys/test-*.pem`, and a test-only PII
encryption key).

## Running the same checks locally

Prerequisites: JDK 17 and a running Docker daemon.

```bash
./gradlew compileJava compileTestJava
./gradlew test
```
