import { expect, test } from '@playwright/test'
import { authenticate, connectRepository, installMockApi } from './mockApi'

// Flow A: Repository → Analysis → Overview
test('Flow A: connect a repository, watch analysis complete, land on overview', async ({ page }) => {
  await authenticate(page)
  await installMockApi(page)

  await connectRepository(page)

  await expect(page.getByRole('heading', { name: 'demo-repo' })).toBeVisible()
  await expect(page.getByText('Java · Spring Boot · Maven · main')).toBeVisible()
})

// Flow B: Repository → Investigation → visible agent trace
test('Flow B: submit an investigation and see streamed agent traces', async ({ page }) => {
  await authenticate(page)
  const state = await installMockApi(page, {
    investigationEvents:
      'event: trace\n' +
      'data: {"id":1,"stepType":"TOOL_CALL","description":"Executed findClass","observation":"PaymentController","timestamp":"2026-12-03T10:00:00"}\n\n' +
      'event: status\n' +
      'data: {"investigationId":4,"status":"COMPLETED"}\n\n',
  })

  await connectRepository(page)
  await page.getByRole('button', { name: 'Investigate', exact: true }).click()
  await expect(page.getByRole('heading', { name: 'Ask Jark about your repository' })).toBeVisible()

  await page.getByLabel('Ask Jark').fill('Why is update() unprotected?')
  await page.getByRole('button', { name: 'Send' }).click()

  await expect(page.getByText('TOOL_CALL · Executed findClass')).toBeVisible()
  await expect(page.getByText(/STATUS · COMPLETED/)).toBeVisible()
  expect(state.investigations.some((item) => item.status === 'IN_PROGRESS')).toBe(true)
})

// Flow G: out-of-scope request is explicitly rejected
test('Flow G: out-of-scope request is classified and explicitly rejected', async ({ page }) => {
  await authenticate(page)
  await installMockApi(page, {
    investigationEvents:
      'event: status\n' +
      'data: {"investigationId":4,"status":"REJECTED_OUT_OF_SCOPE"}\n\n',
  })

  await connectRepository(page)
  await page.getByRole('button', { name: 'Investigate', exact: true }).click()

  await page.getByLabel('Ask Jark').fill('Add a dark mode toggle to the frontend')
  await page.getByRole('button', { name: 'Send' }).click()

  await expect(page.getByText(/STATUS · REJECTED_OUT_OF_SCOPE/)).toBeVisible()
})
