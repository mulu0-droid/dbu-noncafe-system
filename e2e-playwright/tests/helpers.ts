import { expect, type APIRequestContext, type Page } from '@playwright/test'
export const MAILPIT = process.env.MAILPIT_URL ?? 'http://localhost:8025'
export const STAFF_PASSWORD = process.env.DEMO_STAFF_PASSWORD ?? ''
export const pdf = Buffer.from('%PDF-1.4\n1 0 obj <<>> endobj\n%%EOF')

/** Reads the newest 6-digit code Mailpit received for an address (demo emails never leave the machine). */
export async function latestCode(request: APIRequestContext, to: string, notBefore = 0): Promise<string> {
  for (let i = 0; i < 40; i++) {
    const res = await request.get(`${MAILPIT}/api/v1/search`, { params: { query: `to:${to}`, limit: '1' } })
    const msgs = (await res.json()).messages ?? []
    if (msgs.length) {
      const m = await (await request.get(`${MAILPIT}/api/v1/message/${msgs[0].ID}`)).json()
      const code = /\b(\d{6})\b/.exec(m.Text ?? '')?.[1]
      if (code && new Date(m.Date).getTime() >= notBefore) return code
    }
    await new Promise(r => setTimeout(r, 500))
  }
  throw new Error(`No code email for ${to}`)
}

export async function studentLogin(page: Page, request: APIRequestContext, id: string, email: string) {
  const started = Date.now() - 2000
  await page.goto('/identify')
  await page.getByLabel('University ID').fill(id)
  await page.getByRole('button', { name: 'Continue' }).click()
  await page.getByLabel('Verification code').fill(await latestCode(request, email, started))
  await page.getByRole('button', { name: 'Verify' }).click()
  await expect(page.getByRole('heading', { name: 'Eligibility check' })).toBeVisible()
}

export async function staffLogin(page: Page, request: APIRequestContext, username: string) {
  const started = Date.now() - 2000
  await page.goto('/staff/login')
  await page.getByLabel('Username').fill(username)
  await page.getByLabel('Password').fill(STAFF_PASSWORD)

  const loginResponsePromise = page.waitForResponse(response =>
    response.url().includes('/staff/auth/login') &&
    response.request().method() === 'POST'
  )

  await page.getByRole('button', { name: 'Continue' }).click()

  const loginResponse = await loginResponsePromise
  if (!loginResponse.ok()) {
    const body = await loginResponse.json().catch(() => null) as
      { code?: string; message?: string } | null
    throw new Error(
      `Staff login request failed (${loginResponse.status()}): ${
        body?.code ?? body?.message ?? 'No error details'
      }`
    )
  }

  await page.getByLabel('Code').fill(
    await latestCode(request, `${username}@staff.demo.invalid`, started)
  )
  await page.getByRole('button', { name: 'Sign in' }).click()
}
