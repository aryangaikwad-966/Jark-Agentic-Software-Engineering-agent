# ADR 0002: JGraphT for Dependency Relationships

Status: Accepted
Date: 2026-12

## Context

Investigation requires relationship truth: who depends on whom, callers/callees, and cycle
detection. Ad-hoc graph code would be error-prone and untestable.

## Decision

Build the dependency graph with JGraphT (`DependencyGraphService`) and expose it through
`GraphTools` (findDependencies, findDependents, findCallers, findCallees). Graph answers
"how things relate"; it does not perform semantic retrieval.

## Consequences

- Cycle detection and impact analysis are deterministic and unit-testable.
- Graph queries are cheap enough to run inside the agent loop per investigation.
- Graph scope is limited to indexed repository structure, not runtime behavior.
