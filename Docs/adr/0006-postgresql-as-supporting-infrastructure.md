# ADR 0006: PostgreSQL as Supporting Infrastructure Only

Status: Accepted
Date: 2026-12

## Context

The project needs persistence for repositories, investigations, traces, findings, evidence,
plans, approvals, executions, verification results, and evaluation results.

## Decision

Use PostgreSQL + JPA/Hibernate + Flyway migrations as supporting infrastructure. No Redis, Kafka,
Kubernetes, microservices, custom caching, or distributed workflow engines.

## Consequences

- Single-datasource simplicity; schema evolution is explicit via `db/migration` scripts.
- Database work stays proportional to application state needs — no optimization projects.
- Qdrant is optional and disabled in the test profile.
