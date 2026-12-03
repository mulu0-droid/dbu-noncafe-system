import { expect, test } from '@playwright/test'
import { pdf, studentLogin } from './helpers'

// NOT YET EXECUTED by the author. Needs the full demo stack. Uses DEMO0005 (Samuel Getachew).
test('student: sign in with an emailed code, apply, and see the application', async ({ page, request }) => {
  await studentLogin(page, request, 'DEMO0005', 'demo0005@students.demo.invalid')
  await page.getByRole('link', { name: 'Continue to application' }).click()
  await expect(page.getByRole('heading', { name: 'Non-cafe application' })).toBeVisible()
  await page.getByRole('radio', { name: /Ethio telecom/ }).click()
  await page.getByLabel(/^Phone number/).fill('0911223344')
  await page.getByLabel(/CBE account number/).fill('1000123456789')
  await page.locator('#docs').setInputFiles({ name: 'id.pdf', mimeType: 'application/pdf', buffer: pdf })
  await page.getByRole('button', { name: 'Review application' }).click()
  await page.getByRole('button', { name: 'Read Terms and Conditions' }).click()
  const dialog = page.getByRole('dialog')
  await dialog.getByRole('checkbox').check()
  await dialog.getByRole('button', { name: 'Accept and Continue' }).click()
  await page.getByRole('button', { name: 'Submit Application' }).click()
  await expect(page.getByRole('heading', { name: 'Application submitted' })).toBeVisible()
  await page.goto('/my-application')
  await expect(page.getByRole('heading', { name: 'My application' })).toBeVisible()
  await expect(page.getByText('Pending').first()).toBeVisible()
})

test('unknown and known IDs look the same, and a student without a session cannot open protected pages', async ({ page }) => {
  await page.goto('/identify')
  await page.getByLabel('University ID').fill('DEMO9999')
  await page.getByRole('button', { name: 'Continue' }).click()
  await expect(page.getByLabel('Verification code')).toBeVisible() // same screen as for a real ID
  await page.goto('/my-application')
  await expect(page.getByRole('heading', { name: 'Verify your identity' })).toBeVisible()
})



