# Architecture

> **Status:** This document describes the **planned** architecture. Implemented so far: the backend application skeleton (a loopback-only health endpoint) and its database infrastructure (PostgreSQL in Docker Compose, connection pool, Flyway). No application tables or business logic exist yet. Sections are marked **MVP** (Phases 1–4) or **Future** (Phases 5–7).

## Overview

Sentinel consists of a native monitoring agent, a backend API, a relational database, and a web dashboard. A machine learning service and asynchronous processing are planned after the MVP.

```mermaid
flowchart LR
    subgraph Host["Monitored Linux host"]
        Agent["C++ monitoring agent<br/>(reads /proc/stat, /proc/meminfo)"]
    end

    subgraph Platform["Sentinel platform"]
        Backend["Java Spring Boot backend<br/>(REST API, validation, business logic)"]
        DB[("PostgreSQL")]
        ML["Python ML service<br/>(FastAPI, Isolation Forest)<br/>Future"]
        Redis[["Redis Streams<br/>Future"]]
    end

    User(["Operator"])
    Dashboard["Next.js dashboard<br/>(runs in browser)"]

    Agent -->|"HTTP/JSON: register host,<br/>submit metrics"| Backend
    Backend -->|"JDBC via Spring Data JPA"| DB
    User --> Dashboard
    Dashboard -->|"HTTP/JSON: query hosts<br/>and metric history"| Backend

    Backend -.->|"Future: request anomaly scores"| ML
    Backend -.->|"Future: publish metric events"| Redis
    Redis -.->|"Future: consumer groups"| Backend
```

## Component Responsibilities

### C++ Monitoring Agent (MVP)

- Runs on each monitored Linux host.
- Reads CPU counters from `/proc/stat` and memory figures from `/proc/meminfo`. CPU utilization is derived from the difference between two successive samples.
- Validates parsed values (for example, non-negative counters and available memory not exceeding total memory) before sending them.
- Sends metrics to the backend ingestion API over HTTP using JSON.
- Keeps metric collection separate from network transmission, so parsing can be tested with fixture files and transmission failures do not corrupt collection.
- Handles network failures with bounded retries and a bounded local buffer rather than unbounded memory growth.
- Has no database access and no knowledge of other hosts.

### Java Spring Boot Backend (MVP)

- The **single owner** of database access and application business logic.
- Exposes REST endpoints for host registration, metric ingestion, and bounded historical queries.
- Validates every incoming payload with Bean Validation and domain checks, returning consistent error responses with appropriate HTTP status codes.
- Uses DTOs at API boundaries and never exposes persistence entities directly.
- Layers: controllers → services → repositories, with configuration and exception handling kept separate.
- Manages the schema exclusively through Flyway migrations.

### PostgreSQL (MVP)

- Stores host records and time-series metric samples.
- Enforces integrity with primary keys, foreign keys (metric → host), `NOT NULL`, and `CHECK` constraints (for example, percentages between 0 and 100).
- Uses `timestamptz` for all timestamps.
- Planned index: `(host_id, collected_at)` to support bounded per-host range queries.
- Runs in Docker for local development (implemented, see [Database Infrastructure](#database-infrastructure-implemented)).

### Database Infrastructure (Implemented)

```text
Spring Boot backend (host, 127.0.0.1:8080)
  JPA / Hibernate  (validates only, never changes the schema)
  Flyway           (applies db/migration scripts on startup)
  HikariCP pool    (pool "sentinel-db", up to 10 connections)
  PostgreSQL JDBC  --TCP, scram-sha-256-->  127.0.0.1:5433
                                              |  published port, loopback only
Docker Compose project "sentinel"             v
  network sentinel_backend:  postgres (postgres:18.7-trixie), container port 5432
  volume  sentinel_postgres-data  ->  /var/lib/postgresql  (PGDATA /var/lib/postgresql/18/docker)
```

- **JDBC** is Java's standard API for talking to a relational database. The PostgreSQL JDBC driver implements it over PostgreSQL's network protocol.
- **HikariCP** keeps a pool of open JDBC connections and lends them out, because opening a connection (TCP plus authentication) is far slower than reusing one.
- **JPA** is the Java persistence specification, **Hibernate** is the implementation that maps entity classes to tables, and **Spring Data JPA** generates repository implementations on top of it. There are no entities yet.
- **Flyway** owns the schema. Versioned SQL migrations are applied in order on startup and recorded with checksums in `flyway_schema_history`. Hibernate runs with `ddl-auto=validate`, so it can detect a mismatch but never alters the schema.
- The aggregate `/actuator/health` status includes database connectivity (`503 DOWN` when unreachable) without revealing which component failed.
- Automated tests use disposable PostgreSQL containers (Testcontainers) rather than the development database.

Setup and privilege details: [docs/development.md](development.md#local-database) and [backend/README.md](../backend/README.md).

### Next.js Dashboard (MVP)

- Shows an overview of registered hosts and their latest metrics, plus historical charts (Recharts).
- Communicates **only** with the backend API. It never connects to PostgreSQL.
- Keeps API client code separate from presentation components.
- Handles loading, empty, and error states explicitly and labels any demonstration data clearly.

### Python ML Service (Future, Phase 5)

- A FastAPI service that scores metric windows using an Isolation Forest model (scikit-learn).
- Separates preprocessing, training, evaluation, and inference. Training is reproducible through fixed random seeds.
- Called by the backend. It does not read from or write to the database directly. The backend persists anomaly results.

### Redis Streams (Future, Phase 6)

- Decouples metric ingestion from downstream processing (for example, anomaly scoring).
- Uses consumer groups, explicit acknowledgments, and pending-entry recovery.
- Provides at-least-once delivery, so consumers must be idempotent. Exactly-once processing is not claimed.

## Planned Data Flow (MVP)

1. On startup, the agent registers its host with the backend (or confirms an existing registration) and receives a host identifier.
2. At a configured interval, the agent samples `/proc/stat` and `/proc/meminfo`, computes CPU utilization and memory usage, and validates the results.
3. The agent sends a metric payload (host identifier, collection timestamp, metric values) to the ingestion endpoint.
4. The backend validates the payload, rejects malformed or out-of-range values with a `4xx` response, and persists valid samples in a transaction.
5. The dashboard requests host summaries and metric history for a bounded time range. The backend enforces maximum range and result limits.
6. The dashboard renders the latest values and historical charts.

## API Communication

- Protocol: HTTP with JSON request and response bodies.
- Planned endpoint groups (subject to change during Phase 1):
  - Host registration and listing
  - Metric ingestion for a host
  - Historical metric retrieval for a host within a bounded time range
- Errors use a consistent response structure with an HTTP status, an error code, and a human-readable message.
- The API will be versioned by URL prefix (for example `/api/v1/...`) so it can evolve without breaking agents.
- Detailed endpoint documentation will be added when the endpoints are implemented.

## Trust Boundaries

| Boundary | Treatment |
| --- | --- |
| Agent → backend | Agents are **untrusted external clients**. Payloads are validated for type, range, and size, timestamps are checked for plausibility, and the referenced host identifier must exist. Without authentication, the backend **cannot verify that the sender owns that host**: any client that can reach the API can submit metrics for any known host identifier. |
| Browser → backend | The dashboard runs in the user's browser and is equally untrusted. Query parameters such as time ranges and limits are validated and capped server-side. |
| Backend → database | Only the backend holds database credentials, supplied via environment variables. All queries are parameterized. The database port is published on loopback only. In development the backend currently connects as a PostgreSQL superuser. Separate migration and restricted application roles are planned in Milestone 1.2.1, before the first domain-specific migration. |
| Backend → ML service (future) | Internal network only. Inputs and outputs are still validated at the boundary. |

### Validation, Authentication, and Authorization

These are separate controls, and the MVP implements only the first:

- **Input validation** (MVP) checks that a request is well formed: required fields, types, value ranges, payload size, timestamp plausibility, and that referenced records such as the host identifier exist. It protects data integrity but says nothing about who sent the request.
- **Authentication** (not in the MVP) establishes the identity of the caller, for example through a per-agent token or client certificate.
- **Authorization** (not in the MVP) decides whether an authenticated caller may perform an action, for example whether an agent may submit metrics for a specific host.

A host identifier alone is not a credential. Until authentication and authorization exist, host ownership cannot be verified.

### Deployment Restriction

The unauthenticated MVP is intended **only for local development**. Services bind to `localhost`, and the backend must not be exposed to external networks, including other machines on a local network. Authentication, authorization, and TLS are prerequisites for any remote deployment.

## Technology Choices and Rationale

| Choice | Rationale |
| --- | --- |
| C++17 agent | Direct, low-overhead access to `/proc` with predictable resource use. Demonstrates systems programming and RAII-based resource management. |
| Java 21 + Spring Boot | Mature ecosystem for layered REST services, validation, transactions, and testing (JUnit, Mockito, Testcontainers). |
| Maven | Declarative, widely used Java build tool. The Maven Wrapper pins the version for reproducible builds. |
| PostgreSQL | Reliable relational database with strong constraints, `timestamptz`, and good indexing for range queries. Sufficient for MVP data volumes without a specialized time-series database. |
| Flyway | Versioned, reviewable schema migrations. |
| Next.js + TypeScript | Typed, component-based UI with a strong testing ecosystem. Recharts covers time-series visualization. |
| Isolation Forest | Unsupervised, so it needs no labelled anomalies. Efficient on tabular features and interpretable enough for a first approach. |
| Redis Streams | Lightweight log-based messaging with consumer groups, adequate for demonstrating at-least-once processing without heavier brokers. |
| Docker Compose | Reproducible local infrastructure (PostgreSQL, and later Redis) with a single command. |

## Architectural Trade-offs

- **Synchronous ingestion first.** The MVP writes metrics directly in the request path. This is simpler to build, test, and debug, but couples ingestion latency to database latency. Redis Streams is introduced later only after the synchronous path is working and tested.
- **Push-based agent.** Agents push to the backend rather than being scraped. This works through NAT and firewalls and keeps the backend stateless with respect to agent locations, but it requires the backend to defend against misbehaving clients.
- **General-purpose database.** PostgreSQL with indexes and bounded queries is adequate at portfolio scale. Very large retention periods would eventually need partitioning, downsampling, or retention policies.
- **Backend as the sole database owner.** This adds a network hop for the dashboard and the ML service, but it centralizes validation, authorization, and schema knowledge in one place.
- **Monorepo.** Simplifies cross-component changes and documentation, at the cost of per-component CI configuration.

## Known Limitations

- **WSL2 metrics.** When the agent runs inside WSL2, it measures the WSL2 Linux virtual machine (its `/proc` view, CPU allocation, and memory limit). It does **not** directly measure the Windows host, and values can differ from Windows Task Manager.
- The MVP API has no authentication, authorization, or TLS. It cannot verify host ownership and is restricted to local development. It must not be exposed to external networks.
- Metric coverage is initially limited to CPU and memory. Disk and network metrics are later additions.
- No data retention or downsampling policy is defined yet.
- The backend connects to PostgreSQL as a superuser (to be addressed in Milestone 1.2.1), and the database connection is not encrypted. Both are acceptable only for local development.
- Loopback binding keeps services unreachable from other machines but is not a complete security boundary: local processes, Windows programs through WSL2 forwarding, and local browsers can still reach them.
- Anomaly detection, asynchronous processing, and observability tooling are not part of the MVP.
- Delivery from agent to backend is best-effort, with bounded retries. Samples may be lost during extended outages.
