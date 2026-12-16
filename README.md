# Sentinel

Sentinel is an infrastructure monitoring and anomaly detection platform. A native agent collects system performance metrics from Linux hosts. A backend service validates and stores those metrics. A web dashboard visualizes them, and a later machine learning service will flag unusual behavior.

> **Status: Phase 1 (backend and database) in progress.** Milestone 1.1 is complete: a Spring Boot backend skeleton that builds, passes its tests, and exposes a local health endpoint. No monitoring functionality (host registration, metric collection, ingestion, storage, or visualization) has been implemented yet.

## Problem Statement

Operators need to know how their hosts are behaving over time and to notice when behavior deviates from normal. Fixed alert thresholds are simple but brittle: they miss gradual degradation and fire on harmless spikes. Sentinel aims to collect real host metrics reliably, store them with bounded and efficient retrieval, present them clearly, and eventually apply unsupervised anomaly detection to highlight unusual patterns.

## Objectives

- Collect real CPU and memory metrics from Linux using a low-overhead C++ agent.
- Ingest and validate metrics through a Java Spring Boot REST API that treats agents as untrusted clients.
- Persist time-series metrics in PostgreSQL with schema migrations, constraints, and indexes.
- Visualize host status and metric history in a Next.js dashboard.
- Detect anomalies with an Isolation Forest model served by a Python service (later phase).
- Explore asynchronous processing with Redis Streams (later phase).
- Back every component with automated tests and a reproducible local environment.

## Current Status

| Area | Status |
| --- | --- |
| Project documentation and conventions | Complete (Phase 0) |
| Backend API and database | In progress (Phase 1). Application skeleton and health endpoint only. |
| C++ monitoring agent | Planned (Phase 2) |
| Monitoring dashboard | Planned (Phase 3) |
| End-to-end MVP validation and CI | Planned (Phase 4) |
| Anomaly detection service | Planned (Phase 5) |
| Asynchronous processing (Redis Streams) | Planned (Phase 6) |
| Observability and performance testing | Planned (Phase 7) |

### Implemented

- Repository conventions (`.editorconfig`, `.gitattributes`, `.gitignore`)
- Architecture, roadmap, and development environment documentation
- Backend application skeleton (Java 21, Spring Boot 4.2, Maven Wrapper) with a loopback-only health endpoint and automated tests. See [backend/README.md](backend/README.md).

### Planned for the MVP

- Host registration
- CPU and memory metric collection
- Metric ingestion with validation
- PostgreSQL persistence
- Bounded historical metric retrieval
- Basic monitoring dashboard
- Automated tests and reproducible local development

## Planned Architecture

```text
C++ agent  --HTTP/JSON-->  Spring Boot backend  --JDBC-->  PostgreSQL
                                  ^
Next.js dashboard  --HTTP/JSON----+

Later: backend <--> Python ML service (anomaly detection)
       backend  --> Redis Streams --> consumers (asynchronous processing)
```

The backend is the only component that accesses the database. The agent and the dashboard communicate with it through its REST API. See [docs/architecture.md](docs/architecture.md) for component responsibilities, data flow, trust boundaries, and trade-offs.

## Technology Stack

| Component | Technologies |
| --- | --- |
| Monitoring agent | C++17, CMake, GoogleTest |
| Backend | Java 21, Spring Boot, Spring Data JPA, Bean Validation, Flyway, Maven, JUnit, Mockito, Testcontainers |
| Database | PostgreSQL |
| Frontend | Next.js, React, TypeScript, Tailwind CSS, Recharts, Vitest |
| Machine learning (later) | Python 3.12, FastAPI, scikit-learn, pandas, NumPy, pytest |
| Distributed processing (later) | Redis Streams |
| Infrastructure | Docker, Docker Compose, GitHub Actions |
| Observability (later) | Prometheus, Grafana, k6 |

## Roadmap

| Phase | Focus |
| --- | --- |
| 0 | Project foundation |
| 1 | Backend and database |
| 2 | Native monitoring agent |
| 3 | Monitoring dashboard |
| 4 | MVP integration and validation |
| 5 | Machine learning |
| 6 | Distributed processing |
| 7 | Advanced observability and performance |

Detailed objectives, deliverables, and acceptance criteria are in [docs/roadmap.md](docs/roadmap.md).

## Documentation

- [Architecture](docs/architecture.md)
- [Roadmap](docs/roadmap.md)
- [Development environment](docs/development.md)
- [Backend](backend/README.md)
- [Contributing guidelines](CONTRIBUTING.md)

## License

A license has not yet been selected.
