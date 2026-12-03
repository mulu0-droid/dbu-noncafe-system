// REAL-MODE (VITE_USE_MOCK=false) request contract. The backend here is a STUB adapter that records requests and returns scripted responses.
// It checks what the frontend SENDS and how it REACTS. It does NOT test Spring Boot, CORS, cookies or CSRF on a real server.
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { StrictMode } from 'react'
import { BrowserRouter } from 'react-router-dom'
import { beforeAll, beforeEach, describe, expect, it, vi } from 'vitest'
vi.stubEnv('VITE_USE_MOCK', 'false'); vi.stubEnv('VITE_API_BASE_URL', 'http://localhost:8080/api/v1')
type Req = { method: string; url: string; data: any; headers: Record<string, any>; withCredentials?: boolean; baseURL?: string }
let calls: Req[] = []; let script: (r: Req) => { status: number; data?: any }
let api: any, services: any, App: any, Providers: any, pending: any
const student = { id: 's1', universityId: 'DBU1400001', name: 'Sample Student', role: 'STUDENT', department: 'CS', year: 3 }
beforeAll(async () => { ({ api } = await import('../src/api/client')); services = await import('../src/api/services'); App = (await import('../src/App')).default; Providers = (await import('../src/providers')).default; ({ pending } = await import('../src/auth/pending'))
  api.defaults.adapter = async (config: any) => { const r: Req = { method: config.method, url: config.url, data: config.data, headers: { ...config.headers }, withCredentials: config.withCredentials, baseURL: config.baseURL }; calls.push(r)
    const o = script(r); const res = { data: o.data ?? null, status: o.status, statusText: '', headers: {}, config, request: {} }
    if (o.status >= 400) throw Object.assign(new Error('x'), { config, response: res, isAxiosError: true }); return res } })
beforeEach(() => { calls = []; pending.clear(); script = () => ({ status: 200, data: {} }) })
describe('real mode is selected and mock code is not used', () => { it('USE_MOCK=false, base URL from env, cookies enabled', async () => {
  expect(services.USE_MOCK).toBe(false); script = () => ({ status: 200, data: { maskedEmail: 'a•••@u•••', expiresInSeconds: 120, resendAfterSeconds: 30 } }); await services.authApi.start('DBU1400001')
  expect(calls[0]).toMatchObject({ method: 'post', url: '/auth/start', withCredentials: true, baseURL: 'http://localhost:8080/api/v1' }); expect(JSON.parse(calls[0].data)).toEqual({ universityId: 'DBU1400001' }) }) })
describe('endpoint/method/body contract', () => {
  it('auth endpoints', async () => {
    await services.authApi.verifyOtp('DBU1400001', '123456'); await services.authApi.resendOtp('DBU1400001'); await services.authApi.logout(); await services.studentApi.me()
    expect(calls.map(c => `${c.method.toUpperCase()} ${c.url}`)).toEqual(['POST /auth/verify-otp', 'POST /auth/resend-otp', 'POST /auth/logout', 'GET /students/me'])
    expect(JSON.parse(calls[0].data)).toEqual({ universityId: 'DBU1400001', code: '123456' }) })
  it('eligibility + terms are GETs with no ID in URL', async () => { await services.registrationApi.eligibility(); await services.registrationApi.terms()
    expect(calls.map(c => `${c.method.toUpperCase()} ${c.url}`)).toEqual(['GET /registrations/eligibility', 'GET /terms/current']); expect(calls.every(c => !/DBU\d/i.test(c.url))).toBe(true) })
  it('submission is multipart with ONLY network, phone, bankAccountNumber, termsVersion, documents; never name/ID/department; has Idempotency-Key', async () => {
    const f = new FormData(); f.append('network', 'ETHIO_TELECOM'); f.append('phone', '0911223344'); f.append('bankAccountNumber', '1000123456789'); f.append('termsVersion', 'v1'); f.append('documents', new File(['x'], 'a.pdf'))
    await services.registrationApi.submit(f, 'key-123'); const c = calls[0]; expect(`${c.method} ${c.url}`).toBe('post /registrations'); expect(c.headers['Idempotency-Key']).toBe('key-123')
    expect([...new Set([...(c.data as FormData).keys()])].sort()).toEqual(['bankAccountNumber', 'documents', 'network', 'phone', 'termsVersion']) })
})
describe('session is confirmed by the server before the UI trusts it', () => {
  const run = async (me: { status: number }) => { let verified = false // before verify there is no session; afterwards /students/me depends on whether the cookie was accepted
    script = r => r.url === '/students/me' ? (verified && me.status === 200 ? { status: 200, data: student } : { status: 401, data: { code: 'UNAUTH' } })
      : r.url === '/auth/start' ? { status: 200, data: { maskedEmail: 'a•••@u•••', expiresInSeconds: 120, resendAfterSeconds: 30 } } : r.url === '/auth/verify-otp' ? (verified = true, { status: 200, data: student })
      : r.url === '/registrations/eligibility' ? { status: 200, data: { status: 'ELIGIBLE' } } : { status: 200, data: {} }
    window.history.pushState({}, '', '/identify'); const u = userEvent.setup()
    render(<StrictMode><BrowserRouter future={{ v7_startTransition: true, v7_relativeSplatPath: true }}><Providers><App /></Providers></BrowserRouter></StrictMode>)
    await u.type(await screen.findByLabelText('University ID'), 'DBU1400001'); await u.click(screen.getByRole('button', { name: 'Continue' }))
    await u.type(await screen.findByLabelText('Verification code'), '123456'); await u.click(screen.getByRole('button', { name: 'Verify' })) }
  it('verify 200 + /students/me 200 -> eligibility page', async () => { await run({ status: 200 }); expect(await screen.findByRole('heading', { name: 'Eligibility check' })).toBeInTheDocument(); expect(window.location.pathname).toBe('/eligibility') })
  it('verify 200 but NO session (/students/me 401) -> clear error, stays on /verify, no fake success', async () => {
    await run({ status: 401 }); expect(await screen.findByText(/couldn’t start your session/)).toBeInTheDocument(); expect(window.location.pathname).toBe('/verify'); expect(screen.queryByText('Email verified')).toBeNull() })
})
describe('backend text is never shown', () => { it('server message/stack in an error body is ignored', async () => {
  const { errorInfo } = await import('../src/api/errors'); const e = { response: { status: 500, data: { message: 'java.lang.NullPointerException at com.dbu...', code: undefined } } }
  expect(errorInfo(e).key).toBe('err.5xx') }) })
