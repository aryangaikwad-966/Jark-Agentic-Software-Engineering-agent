# Jark — Final Evaluation Report (VXC-260)

This report defines how Jark's two capabilities — **Investigation** and **Remediation** — are
measured independently, how to execute each evaluation suite, and where the latest results live.
The two metric families are deliberately kept separate: a good investigation does not imply a
good remediation and vice versa.

---

## 1. Investigation Metrics

Measured by `AgentBenchmarkRunner` (`com.example.Jark.agent.evaluation`) against
`AgentBenchmarkDataset` cases, and by `RetrievalEvaluationService`
(`com.example.Jark.service.rag.evaluation`) for retrieval quality.

| Metric | Definition | Source |
| --- | --- | --- |
| Finding Precision | TP / (TP + FP) | `AgentEvaluationMetrics.precision` |
| Finding Recall | TP / (TP + FN) | `AgentEvaluationMetrics.recall` |
| F1 Score | 2·P·R / (P + R) | `AgentEvaluationMetrics.f1Score` |
| Evidence Validity | Cases containing all expected evidence fields / total cases | `evidenceValidityRate` |
| Tool-call efficiency | Mean `TOOL_CALL` traces per successful investigation | `averageToolCalls` |
| Investigation Success Rate | COMPLETED investigations / total cases | `investigationSuccessRate` |
| Trace Quality | Mean persisted `AgentTrace` records per case + trace completeness rate (cases with ≥1 DECISION and ≥1 TOOL_CALL step) | `averageTraceCount`, `traceQualityRate` |
| Retrieval quality (supporting) | Recall@K, Precision@K, MRR, NDCG@K, context relevance, token efficiency | `RetrievalEvaluationReport` |

Outcome classification (TP/FP/FN) is deterministic: a case is a TP when the investigation
completes and the produced finding matches the expected finding; FP when it completes with a
non-matching finding; FN when it fails or produces nothing.

### How to run

```bash
cd Backend
# Agent benchmark (requires PostgreSQL via Testcontainers, Ollama LLM, indexed fixture repo)
./mvnw test -Dtest=AgentBenchmarkIntegrationTest -Dspring.profiles.active=test

# Retrieval benchmark + ablation (CI job: rag-evaluation)
./mvnw test -Dtest=RetrievalEvaluationServiceTest,RetrievalBenchmarkDatasetTest,RetrievalBenchmarkRunnerTest,AblationStudyServiceTest -Dspring.profiles.active=test
```

Reports are emitted as markdown via `AgentEvaluationReport.toMarkdown()` and
`RetrievalEvaluationReport`.

---

## 2. Remediation Metrics

Measured by `RemediationBenchmarkRunner` (`com.example.Jark.evaluation.remediation`) from
persisted `Remediation` and `VerificationResult` rows — no LLM required, so results reflect
real execution evidence only.

| Metric | Definition |
| --- | --- |
| Fix Success Rate | Remediations reaching `COMPLETED` / total remediations |
| Verification Pass Rate | Latest verification `PASSED` / remediations with verification |
| Regression Rate | Latest verification `FAILED` / remediations with verification (patch made things worse) |
| Repair Success Rate | Verifications that PASSED after ≥1 repair attempt / total repair attempts |
| Rollback Rate | Remediations ending `ROLLED_BACK` / total remediations |
| Patch Correctness | `PASSED` verification with `diffMatchesPlan` ∧ `intendedFilesModified` ∧ ¬`unexpectedModifications` / verified remediations |
| Scope Compliance | `withinScope` ∧ no unauthorized/unexpected file modifications / total remediations |

Rates are `null` (rendered `n/a`) when their denominator is zero — the report never fabricates
values for suites that did not run.

### How to run

```bash
cd Backend
# Unit-level verification of the metric computation
./mvnw test -Dtest=RemediationBenchmarkRunnerTest

# Live report for a repository (requires the backend running with real remediation data)
curl -H "Authorization: Bearer <token>" \
  "http://localhost:8080/api/v1/repositories/{repositoryId}/evaluations/remediation"
# Markdown variant:
curl -H "Authorization: Bearer <token>" \
  "http://localhost:8080/api/v1/repositories/{repositoryId}/evaluations/remediation?format=markdown"
```

`GET /api/v1/repositories/{repositoryId}/evaluations/remediation` returns the full
`RemediationEvaluationReport` (aggregate metrics + per-remediation case detail) and is protected
by the same repository-ownership checks as the rest of the API.

---

## 3. Environment Requirements for Live Runs

| Dependency | Needed for |
| --- | --- |
| Docker | Testcontainers PostgreSQL (test profile), remediation sandbox execution |
| Ollama (local LLM) | Investigation agent decisions |
| Qdrant (optional) | Semantic retrieval leg of RAG |
| Fixture repositories | `Backend/src/test/resources/fixtures/security-bug-repo` and demo repos |

The remediation evaluation runner itself needs only the application database — it reads
persisted remediation/verification rows.

## 4. Results

Results are produced per-run and emitted as markdown by each runner; they are not checked into
the repository because they depend on the environment and dataset version. CI executes the
unit-level metric tests on every build, and the `rag-evaluation` / `agent-evaluation` jobs run
the deterministic portions of the suites on pull requests.

To capture a release-quality snapshot before tagging:

1. Start Docker, Ollama, and the backend (`SPRING_PROFILES_ACTIVE=local`).
2. Ingest and index the evaluation fixture repositories.
3. Run the investigation benchmark cases and the remediation flows (VXC-250 E2E flows cover
   the UI path; the runners cover the metric path).
4. Record `AgentEvaluationReport.toMarkdown()`, `RetrievalEvaluationReport`, and
   `RemediationEvaluationReport.toMarkdown()` outputs in the release notes.

---

## 5. Multi-LLM vs Single-Model Comparison (VXC multi-model stage)

The multi-LLM stage (`jark.llm.*`) adds independent diagnosis generation and cross-model
falsification within the coordinated investigation pipeline. To compare honestly:

**Baseline (single model):** leave `jark.llm.models` empty — the stage is skipped and only
the existing agent loop runs.

**Multi-model:** configure two or more models, e.g.:

```yaml
jark:
  llm:
    models:
      - id: model-a
        provider: ollama
        model: llama3.1
        roles: [diagnosis, review]
      - id: model-b
        provider: ollama
        model: qwen2.5-coder
        roles: [diagnosis, review]
```

**Benchmark dataset:** `Backend/src/test/resources/evaluation/multillm-scenarios.json` —
16 Spring Boot scenarios including misleading symptoms, plausible-but-wrong fixes,
multi-defect cases, and two cases where abstention (`INSUFFICIENT_EVIDENCE`) is the
correct outcome.

**Metrics to compare (per scenario, averaged over runs):**

- Root-cause accuracy (diagnosis matches `expectedRootCause` or an acceptable alternative)
- False-positive rate (hypotheses later REJECTED by falsification or evidence checks)
- Incorrect-diagnosis rejection rate (reviewer correctly rejects wrong confident diagnoses)
- Abstention quality (insufficient-evidence cases correctly abstain)
- Investigation latency and total model calls (`model_executions` table)

**How to run:** for each scenario, register/ingest the fixture repo, POST an investigation
with the `problemStatement`, then read
`GET /api/v1/repositories/{id}/investigations/{iid}/analysis` for hypotheses, challenge
verdicts, and per-model execution records. Repeat with `jark.llm.models: []` for the
baseline. Do not report superiority claims without measured runs on both configurations.
