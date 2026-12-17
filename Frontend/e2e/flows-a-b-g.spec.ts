import { expect, test } from '@playwright/test'
import { authenticate, connectRepository, goToWorkspace, installMockApi } from './mockApi'

test('workspace navigation is optional and usable on mobile', async ({ page }) => {
  await page.goto('/')
  await page.getByRole('button', { name: 'Get started' }).click()
  const avatarBody = page.locator('.landing-avatar .avatar-body')
  await expect(avatarBody).toHaveCSS('background-color', 'rgb(5, 8, 7)')
  await expect(avatarBody).toHaveCSS('border-radius', '999px')
  const bodySize = await avatarBody.boundingBox()
  if (!bodySize) throw new Error('JARK avatar body is not visible.')
  expect(bodySize.width / bodySize.height).toBeCloseTo(205 / 270, 2)
  await expect(page.locator('.landing-avatar .avatar-eye').first()).toHaveCSS('background-color', 'rgb(0, 255, 156)')
  await expect(page.locator('.landing-avatar .avatar-eye').first()).not.toHaveCSS('box-shadow', 'none')
  const drawer = page.locator('#workspace-navigation')
  await expect(drawer).toBeHidden()
  await page.getByRole('button', { name: 'Open workspace navigation' }).click()
  await expect(drawer).toBeVisible()
  await page.keyboard.press('Escape')
  await expect(drawer).toBeHidden()

  await page.setViewportSize({ width: 390, height: 844 })
  await page.getByRole('button', { name: 'Open workspace navigation' }).click()
  await expect(drawer).toBeVisible()
  await expect(drawer.getByRole('button', { name: 'Reports', exact: true })).toBeVisible()
})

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
  await goToWorkspace(page, 'Investigation')
  await expect(page.getByRole('heading', { name: 'Investigate repository' })).toBeVisible()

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
  await goToWorkspace(page, 'Investigation')

  await page.getByLabel('Ask Jark').fill('Add a dark mode toggle to the frontend')
  await page.getByRole('button', { name: 'Send' }).click()

  await expect(page.getByText(/STATUS · REJECTED_OUT_OF_SCOPE/)).toBeVisible()
})
