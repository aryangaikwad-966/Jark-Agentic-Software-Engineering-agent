import { expect, test, type Page } from '@playwright/test'
import {
  authenticate,
  connectRepository,
  failedVerification,
  installMockApi,
} from './mockApi'

async function gotoPlans(page: Page) {
  await page.getByRole('button', { name: 'Plans', exact: true }).click()
  await expect(page.getByRole('heading', { name: 'Plans & approval' })).toBeVisible()
}

async function approvePlan(page: Page) {
  await gotoPlans(page)
  await expect(page.getByRole('heading', { name: 'Add method-level authorization' })).toBeVisible()
  await page.getByRole('button', { name: 'Approve & execute' }).click()
  await expect(page.getByText('Plan approved.')).toBeVisible()
}

// Flow C: Finding → Plan → Approval → Remediation → Verification → Success
test('Flow C: approve a plan, run remediation, and see verification gates pass', async ({ page }) => {
  await authenticate(page)
  const state = await installMockApi(page)

  await connectRepository(page)
  await approvePlan(page)
  expect(state.plans[0].status).toBe('APPROVED')

  await page.getByRole('button', { name: 'Execution', exact: true }).click()
  await expect(page.getByRole('heading', { name: 'Remediation & verification' })).toBeVisible()

  await page.getByRole('button', { name: 'Run approved remediation' }).click()

  await expect(page.getByText('VERIFICATION · PASSED')).toBeVisible()
  await expect(page.getByText('Verified with evidence')).toBeVisible()
  await page.getByRole('button', { name: 'Diffs' }).click()
  await expect(page.getByText(/diff --git/)).toBeVisible()
})

// Flow D: verification failure → bounded repair → success
test('Flow D: failed verification is repaired within the bounded attempt limit', async ({ page }) => {
  await authenticate(page)
  const state = await installMockApi(page, { verification: failedVerification(21, 0) })
  // Remediation already exists from a prior run; repair flips it to PASSED.
  state.remediations.push({
    id: 41,
    planId: 11,
    strategy: 'AST',
    status: 'COMPLETED',
    diff: 'diff --git a/PaymentController.java b/PaymentController.java\n+@PreAuthorize',
    modifiedFiles: '["src/main/java/com/example/PaymentController.java"]',
    withinScope: true,
  })
  state.plans = state.plans.map((plan) => ({ ...plan, status: 'APPROVED' }))

  await connectRepository(page)
  await page.getByRole('button', { name: 'Verification', exact: true }).click()
  await expect(page.getByText('VERIFICATION · FAILED')).toBeVisible()

  await page.getByRole('button', { name: 'Run bounded repair' }).click()

  await page.locator('.execution-tabs').getByRole('button', { name: 'Verification' }).click()
  await expect(page.getByText('VERIFICATION · PASSED')).toBeVisible()
  await page.locator('.execution-tabs').getByRole('button', { name: 'Repairs' }).click()
  await expect(page.getByText('Repair attempts used')).toBeVisible()
})

// Flow E: repair cannot fix it → rollback restores the workspace
test('Flow E: exhausted repair leads to rollback with recorded evidence', async ({ page }) => {
  await authenticate(page)
  const state = await installMockApi(page, {
    verification: failedVerification(21, 2),
    remediations: [
      {
        id: 41,
        planId: 11,
        strategy: 'AST',
        status: 'COMPLETED',
        diff: 'diff --git a/PaymentController.java b/PaymentController.java\n+@PreAuthorize',
        modifiedFiles: '["src/main/java/com/example/PaymentController.java"]',
        withinScope: true,
      },
    ],
  })
  state.plans = state.plans.map((plan) => ({ ...plan, status: 'APPROVED' }))

  await connectRepository(page)
  await page.getByRole('button', { name: 'Verification', exact: true }).click()

  // Repair is disabled once the bounded attempt budget is exhausted.
  await expect(page.getByRole('button', { name: 'Run bounded repair' })).toBeDisabled()

  await page.getByRole('button', { name: 'Repairs' }).click()
  await page.getByRole('button', { name: 'Manual rollback' }).click()
  // After rollback the remediation card shows ROLLED_BACK via SSE-free REST state on next load;
  // the rollback response updates local state immediately.
  await expect(page.getByText('Rollback completed and workspace restoration was recorded.')).toBeVisible()
})

// Flow F: full click-through — connect → investigate → finding → plan →
// approve → remediate → verify → report
test('Flow F: complete lifecycle from repository connect to engineering report', async ({ page }) => {
  await authenticate(page)
  await installMockApi(page, {
    investigationEvents:
      'event: trace\n' +
      'data: {"id":1,"stepType":"FINDING","description":"Confirmed missing authorization","observation":"PaymentController.update","timestamp":"2026-12-03T10:00:00"}\n\n' +
      'event: status\n' +
      'data: {"investigationId":4,"status":"COMPLETED"}\n\n',
  })

  await connectRepository(page)

  // Investigate
  await page.getByRole('button', { name: 'Investigate', exact: true }).click()
  await page.getByLabel('Ask Jark').fill('Investigate the payment update endpoint')
  await page.getByRole('button', { name: 'Send' }).click()
  await expect(page.getByText('FINDING · Confirmed missing authorization')).toBeVisible()

  // Findings
  await page.getByRole('button', { name: 'Findings', exact: true }).click()
  await expect(page.getByRole('heading', { name: 'Missing authorization on PaymentController.update' })).toBeVisible()

  // Plan + approval
  await approvePlan(page)

  // Remediation + verification
  await page.getByRole('button', { name: 'Execution', exact: true }).click()
  await page.getByRole('button', { name: 'Run approved remediation' }).click()
  await expect(page.getByText('VERIFICATION · PASSED')).toBeVisible()

  // Report
  await page.getByRole('button', { name: 'Reports', exact: true }).click()
  await page.getByRole('button', { name: 'Investigate missing authorization' }).first().click()
  await expect(page.getByText('VERIFIED', { exact: true })).toBeVisible()
  await expect(page.getByText(/All gates passed/)).toBeVisible()
})
