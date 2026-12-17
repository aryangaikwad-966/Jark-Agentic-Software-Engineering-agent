# ADR 0004: Single Adaptive Primary Agent (Superseded)

Status: Superseded by ADR 0007
Date: 2026-12
Superseded: 2026-12

## Context

The original design used one adaptive primary agent for the investigation loop. It did not
describe the later coordinated multi-model diagnosis and evidence-verification pipeline.

## Decision

Preserve `InvestigationAgentService` as the Investigator role and repository-tool loop.
It remains a component of the coordinated JARK pipeline, not the entire investigation
architecture. Diagnosis, cross-model falsification, evidence verification, finding validation
and remediation are handled by the existing services documented in ADR 0007.

## Consequences

- Simpler state machine, easier benchmarking (`AgentBenchmarkRunner`).
- Tool results are serialized JSON fed back into the loop; unsupported tools fail loudly.
- LLM choice is pluggable (Ollama locally); no custom model training.
