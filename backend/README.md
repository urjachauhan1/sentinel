# Sentinel Backend

The backend is the Spring Boot REST service for Sentinel. It will validate and persist metrics submitted by monitoring agents and serve bounded historical queries to the dashboard. It will be the only component with database access. See [docs/architecture.md](../docs/architecture.md).

> **Status: Phase 1, Milestone 1.1 (application foundation).** The application compiles, passes its automated tests, starts, and exposes a local health endpoint. It has **no** database, persistence, host registration, metric ingestion, or metric query endpoints yet.

## Versions

| Item | Version | Notes |
| --- | --- | --- |
| Java | 21 | `java.version` in `pom.xml`. Compiled with `--release 21`. |
| Spring Boot | 4.2.0 | `spring-boot-starter-parent`. Manages all dependency and plugin versions. |
| Spring Framework | 7.1.0 | Managed by Spring Boot. |
| Embedded server | Apache Tomcat 11.0.27 | Managed by Spring Boot. Provided by `spring-boot-starter-webmvc`. |
| JUnit Jupiter | 6.1.3 | Managed by Spring Boot. |
| Maven (via wrapper) | 3.10.3 | Pinned in `.mvn/wrapper/maven-wrapper.properties`, SHA-256 verified. |
| Maven Wrapper | 3.3.4 | `only-script` distribution type: no `maven-wrapper.jar`. |

### Dependencies

| Starter | Scope | Purpose |
| --- | --- | --- |
| `spring-boot-starter-webmvc` | compile | Spring MVC, embedded Tomcat, JSON (Jackson 3) |
| `spring-boot-starter-actuator` | compile | Health endpoint |
| `spring-boot-starter-validation` | compile | Bean Validation (Hibernate Validator) for request payloads in later milestones |
| `spring-boot-starter-webmvc-test` | test | JUnit Jupiter, AssertJ, Mockito, JsonPath, Spring test support, `RestTestClient` |
| `spring-boot-starter-actuator-test` | test | Actuator test support |
| `spring-boot-starter-validation-test` | test | Validation test support |

## Prerequisites

- JDK 21 with `JAVA_HOME` pointing to it. See [docs/development.md](../docs/development.md).
- Network access to Maven Central for the first build. The wrapper downloads Maven, and Maven downloads dependencies into `~/.m2`.

A system-wide Maven installation is **not** required. Always use `./mvnw`.

## Build and Test

Run all commands from the `backend/` directory.

```bash
./mvnw -version        # confirm Maven 3.10.3 running on Java 21
./mvnw clean verify    # compile, run all tests, and package the executable JAR
./mvnw test            # run tests only
```

`clean verify` produces `target/sentinel-backend-0.1.0-SNAPSHOT.jar`. `target/` is ignored by Git.

The tests do not need a database, Docker, or a running application. HTTP tests start their own embedded server on a random free port.

## Run Locally

```bash
./mvnw spring-boot:run
# or, after building:
java -jar target/sentinel-backend-0.1.0-SNAPSHOT.jar
```

To use a different port:

```bash
SENTINEL_SERVER_PORT=18080 java -jar target/sentinel-backend-0.1.0-SNAPSHOT.jar
```

Stop the application with `Ctrl+C`. It shuts down gracefully, letting in-flight requests finish.

## Verify the Health Endpoint

```bash
curl -i -H 'Accept: application/json' http://127.0.0.1:8080/actuator/health
```

Expected response: HTTP `200` with a body like the following.

```json
{"groups":["liveness","readiness"],"status":"UP"}
```

Without an `Accept: application/json` header, the response is the same but uses the actuator's own media type, `application/vnd.spring-boot.actuator.v3+json`.

Every other actuator path, such as `/actuator/env` or `/actuator/heapdump`, returns `404`.

## Configuration

Configuration lives in [`src/main/resources/application.yml`](src/main/resources/application.yml).

| Property | Value | Purpose |
| --- | --- | --- |
| `spring.application.name` | `sentinel-backend` | Application name, also shown in log lines |
| `server.address` | `127.0.0.1` | Listen on the loopback interface only |
| `server.port` | `${SENTINEL_SERVER_PORT:8080}` | HTTP port, default `8080` |
| `management.endpoints.access.default` | `none` | No actuator endpoint is available unless explicitly granted |
| `management.endpoint.health.access` | `read-only` | Grants read access to the health endpoint only |
| `management.endpoints.web.exposure.include` | `health` | Exposes only the health endpoint over HTTP |
| `management.endpoint.health.show-details` | `never` | Hides health indicator details |
| `management.endpoint.health.show-components` | `never` | Hides per-component health status |

### Environment Variables

| Variable | Default | Description |
| --- | --- | --- |
| `SENTINEL_SERVER_PORT` | `8080` | HTTP port for the backend |

No credentials or secrets are required in this milestone.

## Local-Only Restriction

The backend binds to `127.0.0.1` and is reachable only from the same machine. It has no authentication or TLS yet. Do not change `server.address` to a non-loopback address, or expose the port through a proxy or container port mapping, until authentication and transport security are implemented.

## Current Limitations

- No database connection, persistence, or schema migrations.
- No application endpoints. Only `/actuator/health` exists.
- The health status reflects only the application itself. It will include database connectivity once a database is configured.
- No authentication or TLS (local-only use).
- No continuous integration workflow yet.

## Next Milestone

Milestone 1.2 will introduce PostgreSQL (via Docker Compose), Spring Data JPA, and Flyway migrations, with integration tests using Testcontainers. See [docs/roadmap.md](../docs/roadmap.md).
