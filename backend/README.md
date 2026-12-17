# Sentinel Backend

The backend is the Spring Boot REST service for Sentinel. It will validate and persist metrics submitted by monitoring agents and serve bounded historical queries to the dashboard. It is the only component with database access. See [docs/architecture.md](../docs/architecture.md).

> **Status: Phase 1, Milestone 1.2 (database infrastructure).** The application connects to PostgreSQL through a HikariCP pool, runs Flyway on startup, and reports database availability in its health endpoint. There are **no** application tables, entities, host registration, metric ingestion, or metric query endpoints yet.

## Versions

| Item | Version | Notes |
| --- | --- | --- |
| Java | 21 | `java.version` in `pom.xml`. Compiled with `--release 21`. |
| Spring Boot | 4.2.0 | `spring-boot-starter-parent`. Manages all dependency and plugin versions. |
| Spring Framework | 7.1.0 | Managed by Spring Boot. |
| Embedded server | Apache Tomcat 11.0.27 | Managed by Spring Boot. Provided by `spring-boot-starter-webmvc`. |
| Spring Data JPA | 4.2.0 (release train 2026.1.0) | Managed by Spring Boot. |
| Hibernate ORM | 7.4.15.Final | Managed by Spring Boot. JPA provider. |
| HikariCP | 7.1.0 | Managed by Spring Boot. Connection pool. |
| Flyway | 12.11.0 | Managed by Spring Boot. Core plus PostgreSQL module. |
| PostgreSQL JDBC driver | 42.7.14 | Managed by Spring Boot. |
| Testcontainers | 2.0.5 | Managed by Spring Boot. Tests only. |
| JUnit Jupiter | 6.1.3 | Managed by Spring Boot. |
| PostgreSQL server | 18.7 | Docker image tag `postgres:18.7-trixie`, in [`compose.yaml`](../compose.yaml) and the tests. A pinned tag, not an immutable digest. See [docs/development.md](../docs/development.md#local-database). |
| Maven (via wrapper) | 3.10.3 | Pinned in `.mvn/wrapper/maven-wrapper.properties`, SHA-256 verified. |
| Maven Wrapper | 3.3.4 | `only-script` distribution type: no `maven-wrapper.jar`. |

PostgreSQL 18 was chosen over 19.0 (released 2026-11-19) because Flyway 12.11 lists support up to PostgreSQL 18. PostgreSQL 18 is supported upstream until November 2030.

### Dependencies

| Dependency | Scope | Purpose |
| --- | --- | --- |
| `spring-boot-starter-webmvc` | compile | Spring MVC, embedded Tomcat, JSON (Jackson 3) |
| `spring-boot-starter-actuator` | compile | Health endpoint, including the database health indicator |
| `spring-boot-starter-validation` | compile | Bean Validation (Hibernate Validator) for request payloads in later milestones |
| `spring-boot-starter-data-jpa` | compile | Spring Data JPA, Hibernate ORM, JDBC support, HikariCP |
| `spring-boot-starter-flyway` | compile | Runs Flyway migrations on startup |
| `flyway-database-postgresql` | compile | Flyway's PostgreSQL support, a separate module since Flyway 10 |
| `postgresql` | runtime | PostgreSQL JDBC driver. Runtime scope: code never imports it directly. |
| `spring-boot-starter-webmvc-test` | test | JUnit Jupiter, AssertJ, Mockito, JsonPath, Spring test support, `RestTestClient` |
| `spring-boot-starter-actuator-test` | test | Actuator test support |
| `spring-boot-starter-validation-test` | test | Validation test support |
| `spring-boot-starter-data-jpa-test` | test | JPA and JDBC test support |
| `spring-boot-starter-flyway-test` | test | Flyway test support |
| `spring-boot-testcontainers` | test | `@ServiceConnection`: points Spring at a container's URL and credentials |
| `testcontainers-postgresql` | test | `PostgreSQLContainer` for disposable test databases |

No embedded or in-memory database is used. Tests run against the same PostgreSQL version as development.

## Prerequisites

- JDK 21 with `JAVA_HOME` pointing to it. See [docs/development.md](../docs/development.md).
- Docker Engine and Docker Compose, reachable without `sudo`. Needed for the development database **and** for the automated tests.
- OpenSSL, to generate the local database password when creating `.env`. See [Create the Local Credentials](../docs/development.md#create-the-local-credentials).
- Network access to Maven Central and Docker Hub for the first build. The wrapper downloads Maven, Maven downloads dependencies into `~/.m2`, and Docker pulls the PostgreSQL image.

A system-wide Maven installation is **not** required. Always use `./mvnw`.

## Database Setup

The development database runs in Docker Compose from the repository root. See [docs/development.md](../docs/development.md#local-database) for the full setup, including creating `.env`, and for stop, reset, and troubleshooting commands.

```bash
cd ..                          # repository root
docker compose up -d postgres
docker compose ps              # STATUS should show (healthy)
```

## Build and Test

Run all commands from the `backend/` directory.

```bash
./mvnw -version        # confirm Maven 3.10.3 running on Java 21
./mvnw clean verify    # compile, run all tests, and package the executable JAR
./mvnw test            # run tests only
```

`clean verify` produces `target/sentinel-backend-0.1.0-SNAPSHOT.jar`. `target/` is ignored by Git.

**The tests require Docker** but **not** the Compose database or a `.env` file. Each database-backed test context starts its own disposable PostgreSQL container on a random host port and removes it afterwards. See [Test Architecture](#test-architecture).

## Run Locally

The application needs the database settings from the root `.env` file. Docker Compose reads that file automatically, but a Java process does not inherit it. Pass it to Spring Boot explicitly:

```bash
# From backend/, with the Compose database running and healthy
SPRING_CONFIG_IMPORT='file:../.env[.properties]' ./mvnw spring-boot:run

# or, after building:
SPRING_CONFIG_IMPORT='file:../.env[.properties]' java -jar target/sentinel-backend-0.1.0-SNAPSHOT.jar
```

`spring.config.import` with the `[.properties]` hint makes Spring Boot **parse** `.env` as a Java properties file. Nothing in it is executed, unlike `source .env`, which would run the file as shell code. The path is relative to the working directory, so run these commands from `backend/`. Real environment variables take precedence over values in the file.

To use a different HTTP port:

```bash
SENTINEL_SERVER_PORT=18080 SPRING_CONFIG_IMPORT='file:../.env[.properties]' java -jar target/sentinel-backend-0.1.0-SNAPSHOT.jar
```

Stop the application with `Ctrl+C`. It shuts down gracefully: in-flight requests finish and the connection pool closes.

## Verify the Health Endpoint

```bash
curl -i -H 'Accept: application/json' http://127.0.0.1:8080/actuator/health
```

With the database reachable: HTTP `200` and the following body.

```json
{"groups":["liveness","readiness"],"status":"UP"}
```

With the database unreachable: HTTP `503` and `"status":"DOWN"`. The application keeps running and reports `UP` again as soon as the database is back, without a restart. The response never names the failing component or includes database details.

Without an `Accept: application/json` header, the response is the same but uses the actuator's own media type, `application/vnd.spring-boot.actuator.v3+json`.

Every other actuator path, such as `/actuator/env`, `/actuator/flyway`, or `/actuator/heapdump`, returns `404`.

## Configuration

Configuration lives in [`src/main/resources/application.yml`](src/main/resources/application.yml).

| Property | Value | Purpose |
| --- | --- | --- |
| `spring.application.name` | `sentinel-backend` | Application name, also shown in log lines |
| `spring.datasource.url` | `jdbc:postgresql://${SENTINEL_DB_HOST:127.0.0.1}:${SENTINEL_DB_PORT:5433}/${SENTINEL_DB_NAME:sentinel}` | Built from environment variables |
| `spring.datasource.username` | `${SENTINEL_DB_USER:sentinel_app}` | Database user |
| `spring.datasource.password` | `${SENTINEL_DB_PASSWORD}` | No default. Startup fails if missing or empty. |
| `spring.datasource.hikari.pool-name` | `sentinel-db` | Identifies the pool in logs |
| `spring.datasource.hikari.connection-timeout` | `5000` (ms) | Maximum wait to obtain a connection from the pool. Default is 30 s. Not a query timeout. |
| `spring.jpa.hibernate.ddl-auto` | `validate` | Hibernate never creates or alters tables. It only checks entities against the schema. |
| `spring.jpa.open-in-view` | `false` | Database sessions do not stay open for a whole HTTP request |
| `spring.jpa.show-sql` | `false` | SQL statements are not logged |
| `spring.flyway.locations` | `classpath:db/migration` | Migration scripts location |
| `spring.flyway.clean-disabled` | `true` | Flyway's `clean` command (drops everything) cannot run |
| `server.address` | `127.0.0.1` | Listen on the loopback interface only |
| `server.port` | `${SENTINEL_SERVER_PORT:8080}` | HTTP port, default `8080` |
| `management.endpoints.access.default` | `none` | No actuator endpoint is available unless explicitly granted |
| `management.endpoint.health.access` | `read-only` | Grants read access to the health endpoint only |
| `management.endpoints.web.exposure.include` | `health` | Exposes only the health endpoint over HTTP |
| `management.endpoint.health.show-details` | `never` | Hides health indicator details |
| `management.endpoint.health.show-components` | `never` | Hides per-component health status, including the database |

### Connection Pool Settings

HikariCP keeps its defaults (maximum 10 connections, which it also keeps open while idle) because there are no measurements yet that justify different values. Pool sizing is revisited when load testing exists (Phase 7).

`connection-timeout` is lowered from 30 s to 5 s. It is the maximum time a caller waits to **obtain a connection from the pool**, including opening a new one when no idle connection is available. When PostgreSQL refuses connections, startup fails and the health endpoint reports `DOWN` well within that limit (the smoke test measured about 30 ms for a stopped database).

It is **not** a deadline for every database operation. It does not limit query execution or network reads on a connection that has already been obtained. Those are governed by the PostgreSQL JDBC driver's own settings (`connectTimeout`, `loginTimeout`, `socketTimeout`, the last of which is unlimited by default) and by PostgreSQL's `statement_timeout`. None of these is tuned yet. A network path that silently drops packets, instead of refusing connections, could make an in-progress query or health check wait longer than 5 s.

### Missing Password Check

Spring Boot leaves an unresolvable placeholder such as `${SENTINEL_DB_PASSWORD}` in place as literal text instead of failing. `DatabasePasswordValidator` (in `com.sentinel.backend.config`) therefore checks the connection pool's final password before any connection is attempted and stops startup with this message when it is missing, blank, or unresolved:

```text
Database password is not configured. Set SENTINEL_DB_PASSWORD (see .env.example).
```

### Environment Variables

| Variable | Default | Description |
| --- | --- | --- |
| `SENTINEL_SERVER_PORT` | `8080` | HTTP port for the backend |
| `SENTINEL_DB_HOST` | `127.0.0.1` | PostgreSQL host |
| `SENTINEL_DB_PORT` | `5433` | PostgreSQL port |
| `SENTINEL_DB_NAME` | `sentinel` | Database name |
| `SENTINEL_DB_USER` | `sentinel_app` | Database user |
| `SENTINEL_DB_PASSWORD` | none (required) | Database password. Never committed. |

Template: [`.env.example`](../.env.example).

### Development and Test Configuration

| | Development | Automated tests |
| --- | --- | --- |
| Database | Compose service `postgres`, `127.0.0.1:5433`, persistent volume | One disposable container per test context, random host port, discarded afterwards |
| Credentials | `SENTINEL_DB_*` from `.env` | Generated by Testcontainers. `@ServiceConnection` overrides URL, user, and password. |
| Migrations | `db/migration` | `db/migration`, plus the test-only `db/test-migration` in `FlywayMigrationIntegrationTests` |
| Needs `.env` | Yes | No |

Tests cannot reach the development database: every context that loads the application imports `TestcontainersConfiguration`, and `DatabaseConnectivityIntegrationTests` asserts that the pool's JDBC URL is the container's.

## Database Migrations (Flyway)

Migration scripts go in `src/main/resources/db/migration/` (created with the first application migration), named:

```text
V<version>__<description>.sql      e.g. V1__create_hosts_table.sql
```

- **Ordering.** Flyway applies pending migrations in ascending version order (`V1`, `V2`, `V2_1`, `V3`…), each once, on application startup.
- **Schema history.** Every applied migration is recorded in the `flyway_schema_history` table with its version, script name, checksum, execution time, and success flag. Flyway creates this table on first run, even when there are no migrations yet.
- **Checksums.** Flyway stores a checksum of each applied script and compares it on every startup. If an applied file has changed, validation fails with a checksum mismatch and the application does not start.
- **Never edit an applied migration.** The database has already run the old version, so editing the file cannot change it. It only makes code and database disagree, and other databases that already applied the old version would refuse to start. Fix a mistake with a new migration instead.
- **Hibernate does not manage the schema.** If Hibernate created or altered tables (`ddl-auto=update`), the schema would depend on the current entity classes and would not be reviewed, versioned, or reproducible. Hibernate could also never drop or rename safely. Flyway makes every change an explicit, reviewed SQL file, applied the same way in every environment. Hibernate only validates.
- **Clean is disabled.** `flyway clean` drops every object in the schema and is blocked by `clean-disabled: true`.

At this milestone there are no application migrations, so startup logs `No migrations found. Are your locations set up correctly?` as a warning. This is expected until the first application migration is added.

## Test Architecture

| Test class | Type | Needs Docker | Verifies |
| --- | --- | --- | --- |
| `DatabasePasswordValidatorTests` (9) | Unit | No | Missing, empty, blank, and unresolved passwords are rejected without echoing the value. Configured passwords and unrelated beans pass through. |
| `SentinelBackendApplicationTests` (2) | Integration | Yes | Context starts with the database. Application name, loopback binding. |
| `ActuatorEndpointsIntegrationTests` (15) | Integration (HTTP) | Yes | Health `UP` with the database. Details hidden. Only health is exposed. 11 other endpoints and `POST /actuator/shutdown` return `404`. |
| `DatabaseConnectivityIntegrationTests` (5) | Integration | Yes | HikariCP pool `sentinel-db` connected to the test container (not port 5433). `SELECT 1`. PostgreSQL 18. Flyway validated with nothing pending and clean disabled. No tables created by Hibernate. |
| `FlywayMigrationIntegrationTests` (3) | Integration | Yes | A test-only migration is applied and recorded with its checksum. The table uses `timestamptz` and its `CHECK` constraint is enforced. An edited copy of the applied migration fails validation with a checksum mismatch. |
| `DatabaseHealthIntegrationTests` (1) | Integration (HTTP) | Yes | Health turns from `200 UP` to `503 DOWN` (details still hidden) when the test database is stopped. |

Total: 35 tests.

`TestcontainersConfiguration` declares the PostgreSQL container as a Spring bean annotated with `@ServiceConnection`. Spring caches application contexts between test classes with identical configuration, and the container lives as long as its context, so the test run starts one container per distinct context (currently four) rather than one per test. Testcontainers' Ryuk helper container removes any container left behind if the JVM exits abruptly.

The test-only migrations are in the separate test-only locations `src/test/resources/db/test-migration/` and `db/test-migration-edited/`. They are never packaged into the application JAR, and only `FlywayMigrationIntegrationTests` loads them, in its own context and container. Separation comes from the location, not the version number: that test also loads `db/migration`, so if an application migration ever uses version `1000`, Flyway reports a duplicate version and the test fails until the test migration is renumbered.

## Local-Only Restriction

The backend binds to `127.0.0.1`, so other machines cannot reach it. It has no authentication or TLS yet. Do not change `server.address` to a non-loopback address, or expose the port through a proxy or container port mapping, until authentication and transport security are implemented.

Loopback binding is a local-development restriction, **not a complete security boundary**: other processes and users on the same machine, Windows programs through WSL2 `localhost` forwarding, and web pages in a local browser can all send requests to it. See [Loopback Is Not a Security Boundary](../docs/development.md#loopback-is-not-a-security-boundary).

The database user is currently a PostgreSQL superuser. See [Database Privileges](../docs/development.md#database-privileges).

## Current Limitations

- No application tables, entities, or migrations. The schema contains only Flyway's history table.
- No application endpoints. Only `/actuator/health` exists.
- The application connects as a PostgreSQL superuser. Separate administrator, migration, and application roles are planned in [Milestone 1.2.1](../docs/roadmap.md#milestone-121--database-privilege-separation), before the first domain-specific migration.
- The JDBC connection to PostgreSQL is not encrypted. It only crosses the local Docker port mapping.
- No authentication or TLS for the HTTP API (local-only use).
- The full test suite requires Docker (26 of 35 tests).
- No query or socket timeouts are configured (see [Connection Pool Settings](#connection-pool-settings)).
- The PostgreSQL image is referenced by tag, not digest.
- No continuous integration workflow yet.

## Next Milestone

Milestone 1.2.1 separates database roles. The remaining Phase 1 work then adds the host and metric tables as Flyway migrations, followed by host registration, metric ingestion, and bounded retrieval. See [docs/roadmap.md](../docs/roadmap.md).
