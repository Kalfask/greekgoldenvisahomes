# 0005. Maven as build tool

- Status: accepted
- Date: 2026-12-11

## Context
The backend is a single Spring Boot 4 project on Java 25, built by one developer and by GitHub Actions. The build must be the same on every machine and easy to read months later. The developer already uses Maven at work.

## Decision
Maven with the Maven Wrapper (`mvnw`) committed to the repo. Unit tests run with surefire, integration tests (`*IT`, Testcontainers) with failsafe. CI and local checks run `./mvnw -B -ntp verify`.

## Alternatives considered
- **Gradle (Kotlin DSL):** faster incremental builds and a build cache, and more flexible. The flexibility is code in the build file, which is one more thing to learn and debug, and we have no build logic that needs it.

## Consequences
+ Declarative `pom.xml`: every Maven project builds the same way; Spring Initializr, docs and examples cover it fully.
+ The wrapper pins the Maven version, so laptop and CI build identically.
+ `verify` runs unit and integration tests in one command.
− Slower than Gradle on repeated builds; no build cache.
− Custom build logic is awkward (plugins and profiles instead of code).

## Revisit if
Builds become noticeably slow and we need caching or incremental builds, or we want one build with custom logic across backend and frontend.

## See also
- `backend/pom.xml`, `.github/workflows/build.yml`
- Developer Handbook §1.4 (Maven), P0 guide §A4 (Gradle → Maven mapping)
