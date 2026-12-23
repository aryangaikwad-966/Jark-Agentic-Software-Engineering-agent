# JARK — Multi-Agent AI Debugging Agent for Spring Boot

![Release](https://img.shields.io/badge/release-v1.0.0-blue)

JARK is a multi-agent AI debugging system that investigates real Spring Boot repository problems, coordinates independent AI diagnoses, challenges unsupported conclusions, verifies root causes using actual code evidence and safely executes developer-approved remediation.

**Core philosophy: Evidence decides, not AI confidence.**

**Core Thesis:**
"Understand before changing, prove before acting, and verify after acting."

Jark is a **multi-LLM evidence-backed investigation agent**: multiple configured models independently diagnose a problem, independent reviewer models attempt to falsify each hypothesis, and only evidence-backed findings flow into planning and human-approved remediation — verified end-to-end in an isolated Docker workspace.

## Architecture

```
Repository → Repository Intelligence (AST + Dependency Graph + Repository Index) → Hybrid Repository-Aware RAG
  → INVESTIGATION: tool-calling investigation and repository context
  → CROSS-MODEL FALSIFICATION: independent diagnoses → hypothesis normalization → reviewer challenges
  → EVIDENCE-BASED VERIFICATION: Evidence Engine → FindingValidator → reproduction test
  → APPROVED REMEDIATION: Engineering Plan → Human Approval → Bounded Remediation
  → Isolated Docker Workspace → Build + Tests + Static Analysis + Diff/Scope Validation (7 gates)
  → PASS (Accept) / FAIL (Bounded Repair, oscillation-guarded) / FAIL after retry budget (Rollback)
  → Engineering Report → Evaluation
  → MCP server (opt-in, read-only tools)
```

## Technology Stack

**TIER 1 — PRIMARY IDENTITY**
- **Backend:** Java 21, Spring Boot, Maven
- **Agentic AI:** Spring AI investigator role, tool calling, coordinated diagnosis/falsification, structured agent state and persisted decision/engineering traces
- **Multi-LLM:** `jark.llm` model registry — configurable providers (Ollama, OpenAI-compatible), per-model roles (`diagnosis`/`review`), bounded concurrent execution with per-model timeouts and call budgets. Independent diagnoses, structured `ModelDiagnosis`/`ChallengeVerdict` JSON, hypothesis dedup with provenance — **no majority voting**
- **Repository Intelligence:** JavaParser for AST/program structure, JGraphT for dependency relationships, Repository Index for unified querying (cached per workspace fingerprint)
- **Evidence Engine:** Structured evidence model, finding validation, hypothesis↔evidence links, reproduction-test evidence

**TIER 2 — MAJOR AI SUBSYSTEM**
- **RAG:** Embeddings, Qdrant, hybrid retrieval (vector + lexical + metadata/symbol + dependency-aware), reranking, context assembly, agentic retrieval, RAG evaluation and ablation
- **Reproduction Testing:** LLM-generated JUnit 5 tests, strict source validation, sandboxed execution in a scratch workspace copy, honest outcome classification (`DEFECT_REPRODUCED` / `DEFECT_NOT_REPRODUCED` / `TEST_INVALID` / `TEST_EXECUTION_BLOCKED` / `INSUFFICIENT_EVIDENCE`)

**TIER 3 — CONTROLLED ENGINEERING ACTION**
- **Remediation:** AST-aware transformations via a safe annotation allowlist (`@PreAuthorize`, `@Transactional`, `@Async` — literal-argument validated), AI-generated targeted patches where deterministic transformation is insufficient
- **Execution:** Docker sandbox, controlled build/test execution, resource limits, restricted filesystem/network access
- **Verification:** Build, tests, static analysis, diff validation (staged + unstaged + untracked via `GitWorkspaceChanges`), bounded repair with oscillation guard, rollback
- **Planning:** Engineering planning, human approval

**TIER 4 — SUPPORTING PRODUCT INFRASTRUCTURE**
- **Database:** PostgreSQL for application state (repositories, investigations, agent traces, model executions, hypotheses, challenges, evidence, reproduction tests, findings, plans, approvals, executions, verification results, evaluation results) - treated as supporting infrastructure, NOT a major project focus
- **Security:** Spring Security, authentication/authorization, repository isolation, path traversal protection, secret filtering, prompt-injection defenses, unsafe command protection
- **Frontend:** React + TypeScript, SSE for agent status streaming, IDE-style live remediation view (parsed unified-diff explorer + live event console), multi-model analysis panel, reproduction-test panel, animated Jark avatar
- **CI/CD:** Git, GitHub, GitHub Actions, Pull Requests, branch protection, automated quality gates
- **Testing:** JUnit 5, Mockito, Testcontainers

**TIER 5 — OPTIONAL / ONLY IF TIME REMAINS**
- **MCP:** Implemented — MCP-SDK streamable-HTTP server at `/mcp`, opt-in via `jark.mcp.enabled`, read-only repository tools, ownership-checked, 12 passing tests

**EXCLUDED TECHNOLOGIES**
- Redis, Kafka, Kubernetes, Microservices, Distributed service architecture, Complex caching, Complex messaging infrastructure, Custom distributed workflow engines, Huge MCP ecosystem, Multi-agent swarm architecture, Foundation-model training, Custom LLM, Generic multi-language support, Full IDE replacement, Unlimited autonomous coding, Complex voice infrastructure, Arbitrary feature generation

## Intelligence Boundaries

- **AST = Structural Truth**: JavaParser provides deterministic structural analysis
- **JGraphT = Relationship Truth**: Dependency graph provides deterministic relationship analysis
- **RAG = Semantic/Contextual Information**: Hybrid retrieval provides semantic context
- **Tools = Operational Truth**: Agent tools provide operational capabilities
- **Build/Tests = Behavioral Truth**: Execution verification provides behavioral validation
- **Multi-LLM = Competing Hypotheses**: Models propose and falsify; only surviving, evidence-backed hypotheses become findings

## Local Setup

### Prerequisites
- Docker & Docker Compose
- Java 21 (install via Homebrew: `brew install openjdk@21`)
- Maven 3.9+
- Node.js 20+
- Optional: [Ollama](https://ollama.com) for live multi-LLM runs (`ollama serve && ollama pull llama3.1 qwen2.5-coder`)

### Java 21 Setup
If you have multiple Java versions installed, set Java 21 as the default:
```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export PATH="$JAVA_HOME/bin:$PATH"
```

Or use the provided setup script:
```bash
source setup-env.sh
```

### Starting Infrastructure
1. Make sure Docker is running.
2. In the root directory, run:
   ```bash
   docker-compose up -d
   ```
   This starts the PostgreSQL (port 5432) and Qdrant (port 6333) containers.

### Backend Development
1. Navigate to `Backend/`
2. Set up Java 21 environment:
   ```bash
   export JAVA_HOME=/opt/homebrew/opt/openjdk@21
   export PATH="$JAVA_HOME/bin:$PATH"
   ```
3. Verify Java version:
   ```bash
   java -version
   ```
4. Run the Spring Boot application:
   ```bash
   ./mvnw spring-boot:run -Dspring-boot.run.profiles=local
   ```

### Frontend Development
1. Navigate to `Frontend/`
2. Install dependencies:
   ```bash
   npm install
   ```
3. Start the dev server:
   ```bash
   npm run dev
   ```

## Project Scope

Jark is a one-year solo project focused on building a deep, measurable, and defensible Agentic AI system for Java/Spring repositories.

**Primary Capabilities:**
- Investigation: Repository intelligence, multi-LLM hypothesis falsification, and evidence-backed findings
- Verification: Generated reproduction tests executed in a sandboxed workspace copy
- Remediation: Bounded, human-approved code modifications with post-fix re-verification

**Supported Remediation Scope:**
- Localized bug fixes
- Security fixes using existing infrastructure
- Incorrect annotations/configuration (`@PreAuthorize`, `@Transactional`, `@Async` via safe AST ops)
- Deprecated Java/Spring API migrations
- Incorrect method calls
- Transaction-boundary fixes
- Dependency/configuration corrections
- Other small, single-concern, few-file fixes

**Unsupported Scope:**
- Entire application feature generation
- Authentication infrastructure from scratch
- New payment systems
- Large modules
- Arbitrary application generation
- Unlimited autonomous coding

## Development Workflow

Jark follows a professional Git workflow:

**Branching Strategy:**
- `main` → stable/release-ready code
- `develop` → integration branch for upcoming releases
- `feature/*` → new feature/task implementation branches
- `fix/*` → bug fix branches
- `hotfix/*` → critical fixes

**Developer Workflow:**
1. Start from latest `develop`
2. Pull latest remote changes
3. Create feature/fix branch
4. Implement only assigned task and dependencies
5. Write/update tests
6. Run local validation
7. Run Maven validation
8. Review git status and diff
9. Commit logical changes
10. Push branch
11. Open PR against `develop`
12. Run GitHub Actions
13. Fix CI failures
14. Review PR
15. Merge only after required checks pass
16. Delete branch after successful merge

## Documentation

- **TODO.md** - Single source of truth for Jark specification and implementation tasks
- **Docs/PRD.md** - Product Requirements Document (locked)
- **Docs/Design doc.md** - UI/UX Design Document (locked)
- **Docs/Tech doc.md** - Technical Design Document (locked)
- **Docs/evaluation-report.md** - Final evaluation metrics, definitions, and run commands
- **Docs/demo-scenarios.md** - Recorded demo paths (flows A–G) for presentation
- **Docs/adr/** - Architecture Decision Records
- **Frontend/e2e/** - Playwright E2E suite covering flows A–G

## Testing

**Backend** (`Backend/`):
```bash
./mvnw clean verify -Dspring.profiles.active=test   # unit + integration (~365 tests; Testcontainers tests need Docker)
./mvnw test -Dtest=RemediationBenchmarkRunnerTest   # evaluation metric unit tests
./mvnw test -Dtest=MultiModelInvestigationServiceTest -Dtest=ReproductionTestServiceTest -Dtest=AstAnnotationOperationsTest
```

Notable suites: `MultiModelInvestigationServiceTest` (falsification, dedup, failure honesty),
`ReproductionOutcomeClassifierTest` / `GeneratedTestValidatorTest` / `ReproductionTestServiceTest`
(all five outcomes + workspace preservation), `AstAnnotationOperationsTest` (allowlist + injection rejection),
`RepairLoopServiceTest` (oscillation guard), `GitWorkspaceChangesTest`, MCP tool tests (12).

**Frontend** (`Frontend/`):
```bash
npm test              # Vitest unit tests (incl. diff-parser tests)
npm run typecheck     # tsc --noEmit
npm run lint          # ESLint
npm run test:e2e      # Playwright flows A–G (mocked backend; CI runs on release branches)
```

## Multi-LLM Investigation

JARK runs a coordinated investigation pipeline with independent diagnosis and cross-model falsification:

1. **Independent diagnoses** — each configured model investigates the same evidence and returns a structured `ModelDiagnosis` (root cause, confidence, supporting evidence, suggested tools).
2. **Normalization** — diagnoses are deduplicated into `Hypothesis` entities with full provenance (which model proposed what).
3. **Cross-model falsification** — a *different* reviewer model returns a structured `ChallengeVerdict` (SUPPORTED / CHALLENGED / REJECTED / INSUFFICIENT_EVIDENCE / NEEDS_MORE_INVESTIGATION). Reviewer-requested tool calls gather real evidence via bounded read-only tools; results persist as `HypothesisEvidence` and feed the next challenge round.
4. **Adaptive loop** — hypotheses iterate until verdicts stabilize or the round budget is exhausted; models that fail or time out produce honest failure records, never fabricated output.

There is **no majority voting** — verdicts come from structured model output plus deterministic tool evidence.

Configure participants under `jark.llm` (see `application.yml`):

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

With an empty `models` list the stage is skipped. Results are persisted
(`model_executions`, `hypotheses`, `challenge_results`, `hypothesis_evidence`),
streamed as agent traces, and exposed at
`GET /api/v1/repositories/{id}/investigations/{iid}/analysis`.
The 16-scenario comparison dataset lives at
`Backend/src/test/resources/evaluation/multillm-scenarios.json`.

## Reproduction Tests

After a finding is recorded, Jark generates a targeted JUnit 5 reproduction
test from the reported problem, repository source, confirmed evidence and
multi-LLM hypotheses, then executes it inside the Docker sandbox against a
**scratch copy** of the workspace — the original repository is never modified.

The generated source is strictly validated (must live under `src/test/java`,
contain a real `@Test` with assertions, and must not contain `System.exit`,
file mutations, `@Disabled`, assumptions, or static mocking). Maven output is
then classified — a failing test is **never** treated as proof of the defect:

| Outcome | Meaning |
|---|---|
| `DEFECT_REPRODUCED` | Assertion failure attributable to the generated test |
| `DEFECT_NOT_REPRODUCED` | Test passed — defect absent or already fixed |
| `TEST_INVALID` | Compilation error, missing test, or unrelated/non-assertion failure |
| `TEST_EXECUTION_BLOCKED` | Docker/sandbox infrastructure unavailable |
| `INSUFFICIENT_EVIDENCE` | No workspace or the model could not produce a usable test |

Results are persisted (`reproduction_tests`), streamed as agent traces, attached
to the finding as `REPRODUCTION_TEST` evidence, exposed at
`GET /api/v1/repositories/{id}/investigations/{iid}/reproduction-tests`, and
after a passed remediation the **same stored test source** is re-executed as an
`AFTER_FIX` run. Regression coverage comes from the existing `mvn verify`
gates, which run the repository's full test suite on every remediation.

## MCP Server

An opt-in MCP (Model Context Protocol) server exposes read-only Jark tools —
repository inspection, AST analysis, dependency analysis, retrieval — over
streamable HTTP at `/mcp`. Enable with `jark.mcp.enabled=true`; every tool call
is ownership-checked against the authenticated repository. It is a focused
tool interface, not a separate architecture.

## Frontend

- **Welcome splash** — animated Jark avatar intro on every visit (`?` in the topbar replays it)
- **Investigate** — agent trace stream, multi-model analysis panel (hypotheses, verdicts, contradicting evidence, per-model latency), reproduction-test results
- **Execution → IDE Live** — IDE-style remediation view: changed-files explorer, syntax-aware unified-diff viewer, live event console streamed over SSE
- **Findings / Plans / Verification / Reports** — evidence-backed findings, approval-gated plans, 7-gate verification results, engineering reports

## Evaluation

Investigation and remediation are measured independently — see
`Docs/evaluation-report.md` for metric definitions, the single-vs-multi-LLM
comparison methodology, and commands. Remediation metrics are also
exposed live at `GET /api/v1/repositories/{id}/evaluations/remediation`.
The multi-LLM benchmark dataset is `Backend/src/test/resources/evaluation/multillm-scenarios.json`
(16 scenarios including abstention and wrong-fix cases).

Latest live snapshot (v1.0.0): investigation benchmark TP with P/R/F1 = 1.00;
remediation report shows one PASSED verification and one repair→rollback case —
see "Current Status" below and `Docs/evaluation-report.md` §4 for reproduction steps.

## Demo

`Backend/src/test/resources/fixtures/security-bug-repo` is a seeded demo repository
(missing `@PreAuthorize` on `UserController.deleteUser`). Demo scripts are in
`Docs/demo-scenarios.md`.

Suggested demo: connect the fixture repo → ask *"Users without administrator
privileges can access the delete-user functionality"* → watch the agent traces,
multi-model hypotheses and falsification challenges, reproduction-test outcome,
approve the plan, and verify the 7 gates + IDE Live diff.

## Current Status & Known Limitations

**Release:** v1.0.0 — all 28 phases complete.

**Verified live (PostgreSQL 16 + Ollama `qwen2.5-coder:7b` + Docker sandbox):**
- Investigation benchmark (`AgentBenchmarkIntegrationTest`): TRUE POSITIVE,
  Success Rate 100%, Precision/Recall/F1 = 1.00, ~13s latency, 6 agent traces
- Remediation E2E: finding → plan → approval → bounded remediation →
  verification PASSED in the Docker sandbox (build + tests + 7 gates,
  scoped diff, `withinScope=true`)
- Remediation evaluation (`GET /api/v1/repositories/{id}/evaluations/remediation`):
  fix success 50%, verification pass 50%, rollback 50%, patch correctness 50%,
  scope compliance 100% across 2 live cases (one PASSED, one repair→rollback)
- Retrieval benchmark suite: 6/6 tests pass (Recall@1/Precision@1/MRR/NDCG@1 = 1.0)

**Implemented and unit-tested:**
multi-LLM diagnosis + falsification engine, SUPPORTED-hypothesis → finding
conversion (`HypothesisFindingService`, still gated by `FindingValidator`),
reproduction-test generation/execution/classification, AST annotation
remediation, repair-loop oscillation guard, MCP server, git-diff/scope fixes,
frontend analysis + IDE Live panels.

**Known gaps:**
- OpenRewrite / AI_PATCH transform strategies are stubs (AST annotation ops are live)
- SSE emitters are in-memory (single instance)
- Surefire-output parsing is Maven-specific
- Verification runs the project's own `mvn clean verify`; projects that declare
  checkstyle/spotbugs get those gates via their own build configuration

## Technology Protection

**EXCLUDED TECHNOLOGIES:**
- Redis, Kafka, Kubernetes, Microservices, Distributed service architecture, Complex caching, Complex messaging infrastructure, Custom distributed workflow engines, Huge MCP ecosystem, Multi-agent swarm architecture, Foundation-model training, Custom LLM, Generic multi-language support, Full IDE replacement, Unlimited autonomous coding, Complex voice infrastructure, Arbitrary feature generation

**Database Constraint:** PostgreSQL/JPA/Hibernate are supporting infrastructure for Agentic AI state persistence. No complex database optimization, advanced SQL engineering, database sharding, complicated caching architecture, or unnecessary database abstractions.

**MCP Constraint:** MCP is a focused tool interface for interoperability. Do NOT create multiple MCP servers, MCP microservices, dozens of MCP tools, or an MCP ecosystem. Use MCP only where it provides genuine architectural value for tool interoperability.

**Technology Priority Rule:** Every technology must have a clear role in Retrieve → Investigate → Decide → Act → Verify → Evaluate. If a technology does not strengthen this loop, it should NOT be added.
