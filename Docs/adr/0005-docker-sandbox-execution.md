# ADR 0005: Docker Sandbox for Remediation Execution

Status: Accepted
Date: 2026-12

## Context

Remediation modifies real repositories. Builds and tests must run isolated from the host with
bounded time, memory, CPU, filesystem, and network access.

## Decision

Execute verification builds inside per-remediation Docker containers
(`ExecutionSandboxService`, `VerificationService`). Commands run via `docker-java` exec with
stdout/stderr capture and timeout enforcement; containers are destroyed in `finally`.

## Consequences

- `mvn clean verify` + `checkstyle:check` + `spotbugs:check` run against the mutated workspace.
- Verification gates (intended files, scope, diff-match, build, tests, static analysis,
  unexpected modifications) are computed from real `git diff` evidence.
- Requires Docker at runtime; CI provides it via service containers/Testcontainers.
