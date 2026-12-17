import type { Page, Route } from '@playwright/test'

/**
 * In-memory fake of the Jark backend for E2E flows.
 * Mirrors ApiResponse envelopes and the DTO shapes consumed by src/lib/api.ts.
 */
export interface MockPlan {
  id: number
  findingId: number
  investigationId: number
  title: string
  description: string
  rootCause?: string
  affectedFiles?: string
  proposedChanges?: string
  risk?: string
  verificationStrategy?: string
  rollbackStrategy?: string
  scopeBoundaries?: string
  status: string
}

export interface MockRemediation {
  id: number
  planId: number
  strategy: string
  status: string
  diff?: string
  modifiedFiles?: string
  withinScope: boolean
  errorMessage?: string
  rollbackInfo?: string
  approvalId?: number
  approvalDecision?: string
  startedAt?: string
  completedAt?: string
}

export interface MockVerification {
  id: number
  status: string
  intendedFilesModified: boolean
  unauthorizedFilesDetected: boolean
  diffMatchesPlan: boolean
  buildStatus?: string
  testStatus?: string
  staticAnalysisStatus?: string
  unexpectedModifications: boolean
  repairAttemptCount: number
  verificationLog?: string
}

export interface MockState {
  repositoryStatus: string
  plans: MockPlan[]
  remediations: MockRemediation[]
  verification: MockVerification | null
  investigations: Array<{ id: number; repositoryId: number; title: string; status: string; startedAt: string; completedAt?: string }>
  investigationEvents: string
  executionEvents: string
  investigationStarted: boolean
  findings: Array<Record<string, unknown>>
}

const ok = (data: unknown, message?: string) => ({
  success: true,
  ...(message ? { message } : {}),
  data,
  timestamp: new Date().toISOString(),
})

const sse = (body: string) => ({
  status: 200,
  headers: { 'Content-Type': 'text/event-stream', 'Cache-Control': 'no-cache' },
  body,
})

const json = (route: Route, status: number, payload: unknown) =>
  route.fulfill({ status, contentType: 'application/json', body: JSON.stringify(payload) })

export function defaultState(overrides: Partial<MockState> = {}): MockState {
  return {
    repositoryStatus: 'READY',
    plans: [
      {
        id: 11,
        findingId: 7,
        investigationId: 3,
        title: 'Add method-level authorization',
        description: 'Restrict PaymentController.update to authorized roles.',
        rootCause: 'Missing @PreAuthorize on update endpoint.',
        affectedFiles: '["src/main/java/com/example/PaymentController.java"]',
        proposedChanges: '{"operations":[{"type":"ADD_METHOD_ANNOTATION"}]}',
        risk: 'Low — additive annotation only.',
        verificationStrategy: 'mvn clean verify',
        rollbackStrategy: 'git checkout -- .',
        scopeBoundaries: '{"allowedFiles":["src/main/java/com/example/PaymentController.java"]}',
        status: 'PENDING_APPROVAL',
      },
    ],
    remediations: [],
    verification: null,
    investigations: [
      { id: 3, repositoryId: 1, title: 'Investigate missing authorization', status: 'COMPLETED', startedAt: '2026-12-01T10:00:00' },
    ],
    investigationEvents: '',
    executionEvents: '',
    investigationStarted: false,
    findings: [
      {
        id: 7,
        issueType: 'SECURITY',
        severity: 'HIGH',
        title: 'Missing authorization on PaymentController.update',
        description: 'update() lacks role checks.',
        filePath: 'src/main/java/com/example/PaymentController.java',
        lineRange: '42-48',
        validationStatus: 'CONFIRMED',
        suggestedRemediation: 'Add @PreAuthorize("hasRole(\'ADMIN\')")',
      },
    ],
    ...overrides,
  }
}

const passedVerification = (id = 21): MockVerification => ({
  id,
  status: 'PASSED',
  intendedFilesModified: true,
  unauthorizedFilesDetected: false,
  diffMatchesPlan: true,
  buildStatus: 'SUCCESS',
  testStatus: 'PASSED',
  staticAnalysisStatus: 'PASSED',
  unexpectedModifications: false,
  repairAttemptCount: 0,
})

const failedVerification = (id = 21, attempts = 0): MockVerification => ({
  ...passedVerification(id),
  status: 'FAILED',
  diffMatchesPlan: false,
  repairAttemptCount: attempts,
  verificationLog: 'Gate 3 FAILED: changed files do not match approved plan scope',
})

export { passedVerification, failedVerification }

/**
 * Installs a catch-all route for /api/v1/** backed by `state`.
 * Returns the mutable state so specs can flip values between steps.
 */
export async function installMockApi(page: Page, overrides: Partial<MockState> = {}): Promise<MockState> {
  const state = defaultState(overrides)

  await page.route('**/api/v1/**', async (route) => {
    const request = route.request()
    const url = new URL(request.url())
    const path = url.pathname
    const method = request.method()

    // SSE streams. Investigation events are held until the investigation POST
    // arrives, mirroring the real backend which emits only while running.
    if (method === 'GET' && path.endsWith('/investigations/events')) {
      for (let i = 0; i < 100 && !state.investigationStarted; i += 1) {
        await new Promise((resolve) => setTimeout(resolve, 50))
      }
      try {
        return await route.fulfill(sse(state.investigationEvents))
      } catch {
        return
      }
    }
    if (method === 'GET' && path.endsWith('/execution/events')) {
      return route.fulfill(sse(state.executionEvents))
    }

    // Auth
    if (method === 'POST' && path === '/api/v1/auth/login') {
      return json(route, 200, ok({ accessToken: 'e2e-token', tokenType: 'Bearer', userId: 1, username: 'e2e-user' }))
    }
    if (method === 'POST' && path === '/api/v1/auth/register') {
      return json(route, 201, ok({ accessToken: 'e2e-token', tokenType: 'Bearer', userId: 1, username: 'e2e-user' }, 'User registered'))
    }

    // Repositories
    if (method === 'GET' && path === '/api/v1/repositories') {
      return json(route, 200, ok([{ id: 1, userId: 1, name: 'demo-repo', url: 'https://github.com/org/demo-repo.git', branch: 'main', status: 'READY', createdAt: new Date().toISOString(), updatedAt: new Date().toISOString() }]))
    }
    if (method === 'DELETE' && path === '/api/v1/repositories/1') {
      return json(route, 200, ok(null, 'Repository deleted successfully'))
    }
    if (method === 'POST' && path === '/api/v1/repositories') {
      return json(route, 201, ok({ id: 1, name: 'demo-repo', status: 'PENDING' }, 'Repository registered and ingestion started'))
    }
    if (method === 'GET' && path === '/api/v1/repositories/1') {
      return json(route, 200, ok({ id: 1, userId: 1, name: 'demo-repo', url: 'https://github.com/org/demo-repo.git', branch: 'main', status: 'READY', createdAt: new Date().toISOString(), updatedAt: new Date().toISOString() }))
    }
    if (method === 'GET' && path === '/api/v1/repositories/1/status') {
      return json(route, 200, ok({
        id: 1,
        name: 'demo-repo',
        status: state.repositoryStatus,
        isJavaSpring: true,
        detectedTechnologies: ['Java', 'Spring Boot', 'Maven'],
        lastUpdatedAt: new Date().toISOString(),
      }))
    }

    // Investigations
    if (method === 'POST' && /\/repositories\/1\/investigations$/.test(path)) {
      const investigation = {
        id: 4,
        repositoryId: 1,
        title: 'Investigate missing authorization',
        status: 'IN_PROGRESS',
        startedAt: new Date().toISOString(),
      }
      state.investigations = [...state.investigations, investigation]
      state.investigationStarted = true
      return json(route, 202, ok('Investigation started; follow the event stream for status.', null))
    }
    if (method === 'GET' && /\/repositories\/1\/investigations$/.test(path)) {
      return json(route, 200, ok(state.investigations))
    }
    if (method === 'GET' && /\/investigations\/\d+\/analysis$/.test(path)) {
      return json(route, 200, ok({ hypotheses: [], challenges: [], modelExecutions: [] }))
    }
    if (method === 'GET' && /\/investigations\/\d+\/reproduction-tests$/.test(path)) {
      return json(route, 200, ok([]))
    }
    if (method === 'GET' && /\/investigations\/\d+\/traces$/.test(path)) {
      return json(route, 200, ok([]))
    }

    // Findings
    if (method === 'GET' && /\/repositories\/1\/findings$/.test(path)) {
      return json(route, 200, ok(state.findings))
    }
    if (method === 'GET' && /\/findings\/\d+\/evidence$/.test(path)) {
      return json(route, 200, ok([{ id: 1, source: 'AST', type: 'SECURITY', filePath: 'PaymentController.java', lineRange: '42', content: 'Missing @PreAuthorize annotation', confidence: 0.9 }]))
    }

    // Evaluations
    if (method === 'GET' && /\/repositories\/1\/evaluations\/remediation$/.test(path)) {
      return json(route, 200, ok({
        generatedAt: new Date().toISOString(),
        metrics: { totalCases: 1, completedRemediations: 1, verifiedRemediations: 1, fixSuccessRate: 1, verificationPassRate: 1, regressionRate: 0, repairAttempts: 0, repairSuccesses: 0, repairSuccessRate: null, rollbackRate: 0, patchCorrectness: 1, scopeCompliance: 1 },
        cases: [{ remediationId: 41, planId: 11, remediationStatus: 'COMPLETED', verificationStatus: 'PASSED', repairAttemptCount: 0, patchCorrect: true, scopeCompliant: true }],
      }))
    }

    // Plans
    if (method === 'GET' && /\/repositories\/1\/plans$/.test(path)) {
      return json(route, 200, ok(state.plans))
    }
    if (method === 'POST' && /\/repositories\/1\/plans\/findings\/\d+$/.test(path)) {
      return json(route, 201, ok(state.plans[0]))
    }

    // Approvals
    if (method === 'POST' && path === '/api/v1/approvals/approve') {
      const planId = Number(url.searchParams.get('planId'))
      state.plans = state.plans.map((plan) => (plan.id === planId ? { ...plan, status: 'APPROVED' } : plan))
      return json(route, 200, ok({ id: 31, planId, decision: 'APPROVED' }, 'Plan approved'))
    }
    if (method === 'POST' && path === '/api/v1/approvals/reject') {
      const planId = Number(url.searchParams.get('planId'))
      state.plans = state.plans.map((plan) => (plan.id === planId ? { ...plan, status: 'REJECTED' } : plan))
      return json(route, 200, ok({ id: 32, planId, decision: 'REJECTED' }, 'Plan rejected'))
    }

    // Remediations
    if (method === 'GET' && /\/plans\/\d+\/remediations$/.test(path)) {
      return json(route, 200, ok(state.remediations))
    }
    if (method === 'POST' && /\/plans\/\d+\/remediations$/.test(path)) {
      const remediation: MockRemediation = {
        id: 41,
        planId: state.plans[0]?.id ?? 11,
        strategy: 'AST',
        status: 'COMPLETED',
        diff: 'diff --git a/PaymentController.java b/PaymentController.java\n+@PreAuthorize("hasRole(\'ADMIN\')")',
        modifiedFiles: '["src/main/java/com/example/PaymentController.java"]',
        withinScope: true,
        approvalId: 31,
        approvalDecision: 'APPROVED',
        startedAt: new Date().toISOString(),
        completedAt: new Date().toISOString(),
      }
      state.remediations = [remediation, ...state.remediations]
      state.verification = state.verification ?? passedVerification()
      return json(route, 201, ok(remediation, 'Remediation completed; inspect its diff and verification before accepting it.'))
    }
    if (method === 'GET' && /\/remediations\/\d+\/verification$/.test(path)) {
      if (!state.verification) return json(route, 404, { success: false, message: 'Verification result not found' })
      return json(route, 200, ok(state.verification))
    }
    if (method === 'POST' && /\/remediations\/\d+\/verification\/\d+\/repair$/.test(path)) {
      if (state.verification) {
        state.verification = {
          ...state.verification,
          id: state.verification.id,
          status: 'PASSED',
          diffMatchesPlan: true,
          repairAttemptCount: state.verification.repairAttemptCount + 1,
          verificationLog: 'Repair attempt succeeded',
        }
      }
      return json(route, 200, ok(state.verification, 'Bounded repair attempt completed'))
    }
    if (method === 'POST' && /\/remediations\/\d+\/rollback$/.test(path)) {
      const match = path.match(/\/remediations\/(\d+)\/rollback$/)
      const id = Number(match?.[1])
      state.remediations = state.remediations.map((item) =>
        item.id === id ? { ...item, status: 'ROLLED_BACK', rollbackInfo: '{"restored":true}' } : item)
      const rolledBack = state.remediations.find((item) => item.id === id)
      return json(route, 200, ok(rolledBack, 'Rollback completed'))
    }

    // Reports
    if (method === 'GET' && /\/investigations\/\d+\/report$/.test(path)) {
      return json(route, 200, ok({
        reportId: 'RPT-2026-0001',
        investigationId: 3,
        repositoryName: 'demo-repo',
        generatedAt: new Date().toISOString(),
        overallStatus: 'VERIFIED',
        executiveSummary: 'Investigation confirmed a missing authorization finding; remediation verified.',
        markdownReport: '# Engineering Report\n\nAll gates passed.',
      }))
    }

    return json(route, 404, { success: false, message: `Unmocked endpoint: ${method} ${path}` })
  })

  return state
}

/** Seeds an authenticated session before app scripts run. */
export async function authenticate(page: Page) {
  await page.addInitScript(() => {
    localStorage.setItem('jark.accessToken', 'e2e-token')
    localStorage.setItem('jark.username', 'e2e-user')
    localStorage.setItem('jark.userId', '1')
  })
}

/** Drives the Connect → Analysis → Overview path with a READY repository. */
export async function connectRepository(page: Page) {
  await page.goto('/')
  await page.getByRole('button', { name: 'Get started' }).click()
  await page.getByRole('button', { name: 'Connect a repository' }).click()
  await page.getByLabel('Repository URL').fill('https://github.com/org/demo-repo.git')
  await page.getByLabel('Branch').fill('main')
  await page.getByRole('button', { name: 'Analyze repository' }).click()
  await page.waitForURL(/#overview$/)
}

export async function goToWorkspace(page: Page, name: string) {
  await page.getByRole('button', { name: 'Open workspace navigation' }).click()
  await page.getByRole('button', { name, exact: true }).click()
}
