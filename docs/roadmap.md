# Roadmap

Sentinel is developed incrementally. The MVP (Phases 0–4) is completed and validated before machine learning and distributed processing begin. Each phase begins only after the previous phase meets its acceptance criteria.

Status values: **Not started**, **In progress**, **Complete**.

| Phase | Name | Status |
| --- | --- | --- |
| 0 | Project foundation | Complete |
| 1 | Backend and database | In progress |
| 2 | Native monitoring agent | Not started |
| 3 | Monitoring dashboard | Not started |
| 4 | MVP integration and validation | Not started |
| 5 | Machine learning | Not started |
| 6 | Distributed processing | Not started |
| 7 | Advanced observability and performance | Not started |

---

## Phase 0 — Project Foundation

**Status:** Complete. No application functionality was implemented in this phase.

**Objectives**

- Establish a verified, reproducible development environment.
- Define repository conventions and document the planned architecture and milestones.

**Deliverables**

- Verified toolchain: Java 21, Maven, CMake, a C++17 compiler, Python 3.12 with `venv` and `pip`, native Linux Node.js LTS, and Docker with Compose.
- `README.md`, `CONTRIBUTING.md`, `.gitignore`, `.gitattributes`, `.editorconfig`, `.vscode/extensions.json`.
- `docs/architecture.md`, `docs/roadmap.md`, `docs/development.md`.

**Dependencies:** None.

**Acceptance criteria**

- All required tools are installed natively in WSL2 and produce expected version output.
- Docker engine connectivity and Compose are verified from Ubuntu.
- Repository configuration files enforce LF line endings and ignore build outputs and secrets without ignoring legitimate source files.
- Documentation clearly distinguishes implemented from planned functionality and contains no personal or secret information.

---

## Phase 1 — Backend and Database

**Status:** In progress

**Milestones**

| Milestone | Scope | Status |
| --- | --- | --- |
| 1.0 | Preflight verification of Java, Maven, and Docker | Complete |
| 1.1 | Spring Boot application skeleton, Maven Wrapper, loopback-only health endpoint, baseline tests | Complete |
| 1.2 | PostgreSQL via Docker Compose, Spring Data JPA, HikariCP, Flyway, database health, Testcontainers | Complete |
| 1.2.1 | Database privilege separation (proposed, before the first domain-specific migration) | Not started |
| Later | Host and metric schema, host registration, metric ingestion, validation and error handling, bounded retrieval | Not started |

**Objectives**

- Build a validated, tested REST backend that persists host and metric data in PostgreSQL.

**Deliverables**

- Spring Boot project (Java 21, Maven with Maven Wrapper) under `backend/`.
- PostgreSQL via Docker Compose with health checks and persistent volume, bound to localhost.
- Flyway migrations for host and metric tables with keys, constraints, and indexes.
- Endpoints for host registration, metric ingestion, and bounded historical retrieval.
- Consistent error responses and request validation.
- `.env.example` documenting required configuration.
- Unit tests (JUnit, Mockito) and integration tests (Testcontainers with PostgreSQL).

**Dependencies:** Phase 0.

**Acceptance criteria**

- `./mvnw verify` passes, including Testcontainers integration tests.
- Invalid payloads (missing fields, out-of-range values, unknown hosts) are rejected with appropriate `4xx` responses.
- Historical queries enforce maximum time ranges and result sizes.
- Schema is created solely by Flyway migrations on a fresh database.
- No credentials are committed.


### Milestone 1.2.1 — Database Privilege Separation

**Status:** Proposed, not started. Must be completed before the first domain-specific Flyway migration, so that application tables are owned by the correct role from the beginning.

**Problem.** In Milestone 1.2 the backend connects as `sentinel_app`, which the official PostgreSQL image creates as a superuser that owns every database. A bug or injected SQL in the application would have unrestricted control of the database server.

**Planned scope**

- **Bootstrap administrator role**: the image's `POSTGRES_USER`, used only for initialization and administration, never by the application.
- **Flyway migration role**: owns the application schema and its objects. Used only by Flyway, through separate `spring.flyway.user` and `spring.flyway.password` settings.
- **Restricted application role**: not a superuser, cannot create roles or databases, does not own schema objects. Granted `CONNECT` on the database, `USAGE` on the schema, and `SELECT`, `INSERT`, `UPDATE`, `DELETE` on application tables plus `USAGE` on sequences, applied to future objects through `ALTER DEFAULT PRIVILEGES` for the migration role.
- **Separate credentials**: one password per role, generated with the documented no-overwrite procedure and kept in `.env`.
- **Schema permissions**: revoke default `CREATE` on the application schema from `PUBLIC` and from the application role.
- **Fresh-volume initialization**: an idempotent script in `/docker-entrypoint-initdb.d` that creates the roles. Such scripts run only when the data directory is empty.
- **Transition for the existing development database**: documented, non-destructive SQL steps (run as the administrator) that create the new roles on the existing volume without deleting data. A volume reset remains an explicit opt-in alternative.
- **Automated tests** (Testcontainers, using the same initialization script) proving that the application role:
  - is not a superuser and cannot create roles or databases,
  - cannot create, alter, or drop tables,
  - can read and write application tables,
  - and that Flyway migrations succeed as the migration role.

**Acceptance criteria**

- The backend's runtime connection uses the restricted role, and Flyway uses the migration role.
- Privilege-restriction tests pass, along with all existing tests.
- The existing development database is transitioned without data loss.
- Documentation describes each role, its credentials, and the transition procedure.

---

## Phase 2 — Native Monitoring Agent

**Status:** Not started

**Objectives**

- Collect real CPU and memory metrics on Linux and deliver them reliably to the backend.

**Deliverables**

- C++17 CMake project under `agent/`.
- `/proc/stat` CPU utilization and `/proc/meminfo` memory collectors.
- HTTP transmission component, separated from collection, with bounded retries.
- Configuration (backend URL, interval) via file or environment, with validation.
- GoogleTest suite (via CMake FetchContent, pinned version) using fixture files for parsing.

**Dependencies:** Phase 1 ingestion API.

**Acceptance criteria**

- Parsers handle valid, truncated, and malformed fixture files correctly.
- The agent submits real metrics that the backend accepts and stores.
- Backend unavailability triggers bounded retries without crashing or unbounded memory growth.
- Builds cleanly with warnings enabled. All tests pass.

---

## Phase 3 — Monitoring Dashboard

**Status:** Not started

**Objectives**

- Visualize hosts and historical metrics using only the backend API.

**Deliverables**

- Next.js (TypeScript strict mode, Tailwind CSS) project under `frontend/`.
- Host overview and historical metric charts (Recharts).
- API client layer separated from presentation components.
- Loading, empty, and error states.
- Vitest component tests. Playwright where appropriate.

**Dependencies:** Phase 1 retrieval API. Phase 2 for real data.

**Acceptance criteria**

- Dashboard displays real stored metrics for registered hosts.
- Loading, empty, and error states render correctly and are tested.
- TypeScript compiles with strict mode and no errors. Tests pass.
- Any demonstration data is clearly labelled.

---

## Phase 4 — MVP Integration and Validation

**Status:** Not started

**Objectives**

- Verify the complete pipeline and make the setup reproducible.

**Deliverables**

- Documented end-to-end setup from a clean checkout.
- Failure-scenario testing (backend down, database down, invalid agent data).
- GitHub Actions workflows that build and test existing components.
- Security and reliability review. Updated known limitations.

**Dependencies:** Phases 1–3.

**Acceptance criteria**

- Agent → backend → database → dashboard flow verified with real metrics.
- CI runs and passes the real test suites for all implemented components.
- Setup documentation reproduces a working environment.

---

## Phase 5 — Machine Learning

**Status:** Not started

**Objectives**

- Detect anomalous host behavior using unsupervised learning.

**Deliverables**

- FastAPI service under `ml-service/`.
- Documented preprocessing and feature selection.
- Isolation Forest training with fixed seeds and separate training and evaluation data.
- Evaluation report that distinguishes synthetic from real data.
- Backend integration for storing and exposing anomaly results.
- pytest suite for preprocessing and inference.

**Dependencies:** Phase 4 (sufficient stored metric history).

**Acceptance criteria**

- Training is reproducible from documented commands.
- Evaluation metrics are reported from actual runs, with assumptions and limitations stated.
- Missing or invalid observations are handled and tested.

---

## Phase 6 — Distributed Processing

**Status:** Not started

**Objectives**

- Decouple ingestion from downstream processing using Redis Streams.

**Deliverables**

- Redis via Docker Compose.
- Producer in the ingestion path. Consumer groups for downstream processing.
- Acknowledgments, pending-entry recovery, bounded retries, and idempotent handling of duplicates.
- Documentation of delivery guarantees (at-least-once).

**Dependencies:** Phase 4. Phase 5 if anomaly scoring is the consumer.

**Acceptance criteria**

- Duplicate deliveries do not create duplicate records.
- Consumer restarts recover unacknowledged messages.
- Failure scenarios are covered by tests.

---

## Phase 7 — Advanced Observability and Performance

**Status:** Not started

**Objectives**

- Measure and document system performance with real data.

**Deliverables**

- Prometheus metrics and Grafana dashboards where appropriate.
- k6 load tests for ingestion and query endpoints.
- Measurements of ingestion throughput, API latency, agent resource overhead, and database query performance.

**Dependencies:** Phase 4.

**Acceptance criteria**

- Performance results are reproducible and documented with test conditions and hardware context.
- No unverified performance claims are published.
