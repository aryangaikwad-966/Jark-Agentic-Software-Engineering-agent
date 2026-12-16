# ADR 0007: Multi-Agent Investigation Pipeline

Status: Accepted
Date: 2026-12

## Context

ADR 0004 established a single adaptive primary agent for the investigation loop. The
multi-LLM stage (`MultiModelInvestigationService`) was added later as an independent
diagnosis + falsification pass, but initially ran as a disconnected side-pipeline: its
hypotheses never influenced finding generation.

The requirement is a coordinated team of specialized roles — Investigator, Diagnosis
Agents, Critic/Reviewer Agents, Evidence Agent, Finding Agent, Remediation Agent —
without rebuilding working modules or spawning six separate LLM instances.

## Decision

Keep ADR 0004's single adaptive agent for the tool-use investigation loop. Layer the
multi-agent responsibilities as orchestrated roles over existing services:

- **Investigator** — `InvestigationAgentService` (unchanged adaptive loop).
- **Diagnosis Agents** — `MultiModelInvestigationService` + `ModelExecutionService`;
  independent per-model diagnoses with provenance.
- **Critic/Reviewer Agents** — challenge verdicts (`SUPPORTED`, `CHALLENGED`,
  `REJECTED`, `INSUFFICIENT_EVIDENCE`) inside the same falsification stage; bounded
  adaptive evidence-gathering loop with model-call budget.
- **Evidence Agent** — `HypothesisFindingService` verifies claimed locations via
  read-only investigation tools (`readFile`, `findClass`) before recording;
  `EvidenceEngine` attaches traceable repository evidence.
- **Finding Agent** — `HypothesisFindingService` converts surviving hypotheses into
  `PENDING_VALIDATION` findings; `FindingValidator` is the sole gate to `CONFIRMED`.
  A `SUPPORTED` verdict never auto-confirms a finding.
- **Remediation Agent** — existing plan → approval → isolated workspace → verification
  → repair/rollback pipeline (unchanged).

An agent is an orchestrated role, not a separate LLM instance or package. Roles reuse
the model registry, execution service, investigation tools, evidence engine and
remediation architecture. No majority voting: falsification verdicts and deterministic
evidence validation decide.

## Consequences

- The pipeline is connected to the real execution path: investigation → independent
  diagnosis → cross-model falsification → evidence validation → finding generation →
  approved remediation → verification.
- Shared investigation state lives in existing entities (`Investigation`, `Hypothesis`,
  `HypothesisEvidence`, `Finding`, `AgentTrace`); no new orchestration framework.
- Package layout stays capability-based (`agent/llm`, `agent/service`, `evidence/`,
  `validator/`, `service/`); agent roles are classes, not folders.
- Live end-to-end verification still requires Ollama + Docker; unit tests cover the
  orchestration logic with mocked models.
