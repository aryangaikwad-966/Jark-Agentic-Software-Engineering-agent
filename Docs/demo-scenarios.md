# Demo Scenarios

Recorded demo paths for presenting Jark end-to-end. All UI flows are covered by the Playwright
suite in `Frontend/e2e/`; the scenarios below map them to a live system.

## Demo repository

`Backend/src/test/resources/fixtures/security-bug-repo` is a minimal Spring Boot/Maven project
with a deliberately seeded issue:

- `UserController.deleteUser` is missing `@PreAuthorize` — an unauthorized destructive endpoint.
- `UserService.deleteUser` performs the deletion without authorization checks.

To demo against it, register it as a repository (local path ingestion) or point Jark at any
Java/Spring repo with known issues.

## Scenario 1 — Investigation (Flow B)

1. Connect the demo repository and wait for analysis to reach `READY`.
2. Open **Investigate** and ask: *"Investigate the UserController and check if the
   deleteUser endpoint has proper authorization."*
3. Show the streamed agent traces (tool calls, observations) — never hidden reasoning.
4. Open **Findings** to show the evidence-backed `SECURITY` finding on
   `UserController.deleteUser`.

## Scenario 2 — Plan → Approval → Remediation → Verification (Flows C/F)

1. Open **Plans**, review the generated engineering plan (root cause, affected files, risk,
   verification and rollback strategy), and click **Approve & execute**.
2. Open **Execution → Run approved remediation**.
3. Show the applied diff (`@PreAuthorize` added to `deleteUser`) in the **Diffs** tab.
4. Show the **Verification** tab: all seven gates pass — build, tests, Checkstyle, SpotBugs,
   diff/scope checks.
5. Open **Reports** and generate the lifecycle report for the investigation.

## Scenario 3 — Failure → Repair → Rollback (Flows D/E)

Use a fixture where the first remediation fails verification (e.g. static analysis or a
diff-scope mismatch):

1. Run remediation, show `VERIFICATION · FAILED` with gate evidence.
2. Click **Run bounded repair** (max 2 attempts) — show a repaired `PASSED` result, or
   exhaust attempts to demonstrate **Rollback** restoring the workspace with recorded evidence.

## Scenario 4 — Out-of-scope rejection (Flow G)

Ask Jark for a feature request unrelated to repository defects (e.g. *"Add a dark mode
toggle"*). The request is classified `OUT_OF_SCOPE` and explicitly rejected — no findings,
no plan, no remediation.

## Scenario 5 — Evaluation metrics

```bash
curl -H "Authorization: Bearer <token>" \
  "http://localhost:8080/api/v1/repositories/{id}/evaluations/remediation?format=markdown"
```

Shows fix success, verification pass, regression, repair, rollback, patch correctness, and
scope compliance computed from persisted evidence. See `Docs/evaluation-report.md`.
