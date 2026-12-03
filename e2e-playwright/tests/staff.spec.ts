import { expect, test } from '@playwright/test'
import { staffLogin } from './helpers'

// NOT YET EXECUTED by the author. Needs the demo stack and DEMO_STAFF_PASSWORD (from .env) in the environment.
test('manager signs in with password + emailed code and sees the application queue', async ({ page, request }) => {
  await staffLogin(page, request, 'demo.manager')
  await expect(page.getByRole('heading', { name: 'Applications' })).toBeVisible()
  await expect(page.getByRole('link', { name: 'Settings' })).toBeVisible()
})

test('ICT admin has no access to applications (UI and API)', async ({ page, request }) => {
  await staffLogin(page, request, 'demo.ict')
  await expect(page.getByRole('heading', { name: 'Staff accounts' })).toBeVisible()
  await expect(page.getByRole('link', { name: 'Applications' })).toHaveCount(0)
  await page.goto('/staff/applications')
  await expect(page.getByRole('heading', { name: 'Staff accounts' })).toBeVisible() // redirected home
  const res = await page.request.get('/api/v1/admin/registrations')
  expect(res.status()).toBe(403) // the backend refuses, regardless of what the UI shows
})

test('a wrong password is refused with a generic message', async ({ page }) => {
  await page.goto('/staff/login')
  await page.getByLabel('Username').fill('demo.manager')
  await page.getByLabel('Password').fill('definitely-not-the-password-1')
  await page.getByRole('button', { name: 'Continue' }).click()
  await expect(page.getByText('Username or password is not correct.')).toBeVisible()
})
