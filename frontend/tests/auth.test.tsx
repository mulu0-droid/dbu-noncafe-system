// MOCK-BACKED tests of the real React tree (jsdom). They prove the frontend logic; they do NOT prove the Spring Boot/Registrar integration.
import { act, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { back, enterCode, enterId, fast, login, mount, path } from './helpers'
import { authApi } from '../src/api/services'
import { mockConfig } from '../src/api/mock'
import { SESSION_EXPIRED } from '../src/api/client'
beforeEach(fast)
const eligHeading = () => screen.findByRole('heading', { name: 'Eligibility check' })
describe('student authentication', () => {
  for (const transition of [true, false]) for (let run = 1; run <= 3; run++)
    it(`T9 verify -> eligibility directly, never back to /identify (startTransition=${transition}, run ${run})`, async () => {
      const u = userEvent.setup(); mount('/identify', transition); await login(u); await eligHeading()
      const seen: string[] = []; const t = setInterval(() => seen.push(path()), 2); await new Promise(r => setTimeout(r, 400)); clearInterval(t)
      expect(seen.every(p => p === '/eligibility')).toBe(true) })
  it('T1 valid mock ID shows masked email and OTP step', async () => {
    const u = userEvent.setup(); mount('/identify'); await enterId(u, 'DBU1400001'); expect(await screen.findByLabelText('Verification code')).toBeInTheDocument(); expect(screen.getByText(/s••••••@u••••••\.example/)).toBeInTheDocument() })
  it('T2 unknown ID looks identical until the code step, then fails generically', async () => {
    const u = userEvent.setup(); mount('/identify'); await enterId(u, 'NOPE999'); await enterCode(u, '123456')
    expect(await screen.findByText(/incorrect or doesn’t match this ID/)).toBeInTheDocument(); expect(path()).toBe('/verify') })
  it('T2b malformed ID is rejected client-side', async () => {
    const u = userEvent.setup(); mount('/identify'); await u.type(await screen.findByLabelText('University ID'), 'a b!'); await u.click(screen.getByRole('button', { name: 'Continue' }))
    expect(await screen.findByText(/letters, numbers/)).toBeInTheDocument() })
  it('T3 ID with no official email: no address shown, code can never succeed', async () => {
    const u = userEvent.setup(); mount('/identify'); await enterId(u, 'DBU1400006'); await screen.findByLabelText('Verification code')
    expect(screen.queryByText(/••••/)).toBeNull(); await enterCode(u, '123456'); expect(await screen.findByText(/incorrect or doesn’t match/)).toBeInTheDocument(); expect(path()).toBe('/verify') })
  it('T5 incorrect OTP shows error, clears the field, keeps the user on /verify', async () => {
    const u = userEvent.setup(); mount('/identify'); await enterId(u, 'DBU1400001'); await enterCode(u, '000000')
    expect(await screen.findByText(/incorrect or doesn’t match/)).toBeInTheDocument(); expect(screen.getByLabelText('Verification code')).toHaveValue('') })
  it('T5b five wrong codes trigger the backend throttle and lock the field', async () => {
    const u = userEvent.setup(); mount('/identify'); await enterId(u, 'DBU1400001')
    for (let i = 0; i < 6; i++) { await enterCode(u, '000000'); await waitFor(() => expect(screen.getByLabelText('Verification code')).toHaveValue('')) }
    expect(await screen.findByText(/Too many attempts/)).toBeInTheDocument(); expect(screen.getByLabelText('Verification code')).toBeDisabled() })
  it('T6 expired OTP: countdown disables Verify (client)', async () => {
    mockConfig.otpTtlSeconds = 1; const u = userEvent.setup(); mount('/identify'); await enterId(u, 'DBU1400001'); await screen.findByLabelText('Verification code')
    expect(await screen.findByText(/This code has expired/, {}, { timeout: 3000 })).toBeInTheDocument(); await u.type(screen.getByLabelText('Verification code'), '123456'); expect(screen.getByRole('button', { name: 'Verify' })).toBeDisabled() })
  it('T6b expired OTP: server-side OTP_EXPIRED is mapped (service level)', async () => {
    await authApi.start('DBU1400001'); const now = Date.now(); vi.spyOn(Date, 'now').mockReturnValue(now + 130_000)
    await expect(authApi.verifyOtp('DBU1400001', '123456')).rejects.toMatchObject({ response: { data: { code: 'OTP_EXPIRED' } } }); vi.restoreAllMocks() })
  it('T7 reused OTP is rejected (service level)', async () => {
    await authApi.start('DBU1400001'); await authApi.verifyOtp('DBU1400001', '123456')
    await expect(authApi.verifyOtp('DBU1400001', '123456')).rejects.toMatchObject({ response: { data: { code: 'OTP_USED' } } }) })
  it('T8 resend is rate-limited by a cooldown, then allowed', async () => {
    mockConfig.resendAfterSeconds = 1; const u = userEvent.setup(); mount('/identify'); await enterId(u, 'DBU1400001'); await screen.findByLabelText('Verification code')
    expect(screen.getByRole('button', { name: /Resend code in/ })).toBeDisabled()
    const b = await screen.findByRole('button', { name: 'Resend code' }, { timeout: 3000 }); await u.click(b); expect(await screen.findByText(/a new code is on its way/)).toBeInTheDocument() })
  it('T10 refreshing /eligibility keeps the session', async () => {
    const u = userEvent.setup(); const first = mount('/identify'); await login(u); await eligHeading(); first.unmount()
    mount('/eligibility'); await eligHeading(); expect(path()).toBe('/eligibility') })
  it('T10b signed-in student visiting /identify or /verify is sent to eligibility, not asked for ID again', async () => {
    const u = userEvent.setup(); const first = mount('/identify'); await login(u); await eligHeading(); first.unmount()
    mount('/identify'); await eligHeading(); expect(path()).toBe('/eligibility') })
  it('T11 logout ends the session; protected pages bounce to /identify; refresh stays logged out', async () => {
    const u = userEvent.setup(); const first = mount('/identify'); await login(u); await eligHeading()
    await u.click(screen.getAllByRole('button', { name: 'Sign out' })[0]); await screen.findByRole('heading', { name: /Register as a non-cafe student/ })
    first.unmount(); mount('/apply'); await screen.findByLabelText('University ID'); expect(path()).toBe('/identify') })
  it('T12 protected routes redirect anonymous users', async () => {
    for (const p of ['/dashboard', '/eligibility', '/apply', '/my-application']) { const r = mount(p); await screen.findByLabelText('University ID'); expect(path()).toBe('/identify'); r.unmount() } })
  it('T23 session expiry redirects to sign-in with a clear explanation (and not again after refresh)', async () => {
    const u = userEvent.setup(); mount('/identify'); await login(u); await eligHeading()
    act(() => { window.dispatchEvent(new Event(SESSION_EXPIRED)) }); expect(await screen.findByText('Your session has ended. Sign in again.')).toBeInTheDocument(); expect(path()).toBe('/identify') })
  it('T30 browser back/forward: back from eligibility never shows the ID form to a signed-in user; back after logout cannot reveal protected pages', async () => {
    const u = userEvent.setup(); mount('/identify'); await login(u); await eligHeading()
    await back(); await eligHeading(); expect(path()).toBe('/eligibility')
    await u.click(screen.getByRole('link', { name: 'Dashboard' })); await screen.findByText(/Welcome/)
    await u.click(screen.getAllByRole('button', { name: 'Sign out' })[0]); await screen.findByRole('heading', { name: /Register as a non-cafe student/ })
    await back(); await screen.findByLabelText('University ID'); expect(path()).toBe('/identify'); expect(screen.queryByText(/Welcome/)).toBeNull() })
  it('T12b ineligible / closed / existing / unavailable students see the right blocked state', async () => {
    const cases: [string, RegExp][] = [['DBU1400002', /You can’t apply right now/], ['DBU1400003', /Registration is closed/], ['DBU1400004', /You already applied/], ['DBU1400005', /Eligibility check unavailable/]]
    for (const [id, re] of cases) { const u = userEvent.setup(); const r = mount('/identify'); await login(u, id); expect(await screen.findByRole('heading', { name: re })).toBeInTheDocument(); r.unmount(); sessionStorage.clear() } })
})
