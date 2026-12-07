# ADR 0004: One Adaptive Primary Agent

Status: Accepted
Date: 2026-12

## Context

Multi-agent swarms add orchestration complexity and cost. Jark's investigation loop is a
single decision cycle: classify → plan → call tools → gather evidence → conclude.

## Decision

Use one adaptive primary agent (`InvestigationAgentService`) with Spring AI tool calling,
structured decisions (`InvestigationDecision`), and persisted `AgentTrace` records. Hidden
chain-of-thought is never exposed; only observable actions/observations are stored and streamed.

## Consequences

- Simpler state machine, easier benchmarking (`AgentBenchmarkRunner`).
- Tool results are serialized JSON fed back into the loop; unsupported tools fail loudly.
- LLM choice is pluggable (Ollama locally); no custom model training.
