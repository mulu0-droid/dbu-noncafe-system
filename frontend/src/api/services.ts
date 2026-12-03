import { api } from './client'
import type { Student, Eligibility, Terms, SubmitResult, MyRegistration, AppNotification } from '../types'
// Uploads (up to 3 x 5 MB) get their own, longer timeout. Ordinary API calls keep the 20 s default in client.ts.
export const UPLOAD_TIMEOUT_MS = 120_000
// Vite replaces this at build time; with VITE_USE_MOCK=false the dynamic import below is dead code and the mock module
// (fictional students, demo OTP) is NOT shipped. scripts/check-prod-bundle.mjs verifies this.
export const USE_MOCK = import.meta.env.VITE_USE_MOCK !== 'false'
const mock = () => import('./mock')
const d = <T,>(p: Promise<{ data: T }>) => p.then(r => r.data)
// No student-facing call puts an id in a URL or query: ownership comes from the session (/me endpoints) and is enforced by the backend.
export interface StartResult { maskedEmail?: string; expiresInSeconds: number; resendAfterSeconds: number }
export const authApi = {
  start: async (universityId: string): Promise<StartResult> => USE_MOCK ? (await mock()).authMock.start(universityId) : d(api.post('/auth/start', { universityId })),
  verifyOtp: async (universityId: string, code: string): Promise<Student> => USE_MOCK ? (await mock()).authMock.verifyOtp(universityId, code) : d(api.post('/auth/verify-otp', { universityId, code })),
  resendOtp: async (universityId: string): Promise<StartResult> => USE_MOCK ? (await mock()).authMock.resendOtp(universityId) : d(api.post('/auth/resend-otp', { universityId })),
  logout: async () => USE_MOCK ? (await mock()).authMock.logout() : d(api.post('/auth/logout')),
}
export const studentApi = { me: async (): Promise<Student> => USE_MOCK ? (await mock()).authMock.me() : d(api.get('/students/me')) }
export const registrationApi = {
  eligibility: async (): Promise<Eligibility> => USE_MOCK ? (await mock()).regMock.eligibility() : d(api.get('/registrations/eligibility')),
  // ASSUMPTION (NOT in the agreed endpoint list): GET /terms/current returns the current approved terms. Confirm or replace.
  terms: async (): Promise<Terms> => USE_MOCK ? (await mock()).regMock.terms() : d(api.get('/terms/current')),
  // Idempotency-Key: the backend should return the first result for a repeated key. Acceptance is recorded by the backend from `termsVersion` at submission.
  submit: async (form: FormData, key: string, onProgress?: (pct: number) => void): Promise<SubmitResult> => USE_MOCK ? (await mock()).regMock.submit(key, form)
    : d(api.post('/registrations', form, { headers: { 'Idempotency-Key': key }, timeout: UPLOAD_TIMEOUT_MS, onUploadProgress: e => onProgress?.(Math.round(((e.loaded ?? 0) / (e.total || 1)) * 100)) })),
  // The student's own application (404 NOT_FOUND when none). Ownership comes from the session.
  mine: async (): Promise<MyRegistration> => USE_MOCK ? (await mock()).mineMock() : d(api.get('/registrations/me')),
  // Answer to a staff "correction required" request: PUT /registrations/me (multipart; documents optional).
  resubmit: async (form: FormData, onProgress?: (pct: number) => void): Promise<SubmitResult> => USE_MOCK ? (await mock()).resubmitMock()
    : d(api.put('/registrations/me', form, { timeout: UPLOAD_TIMEOUT_MS, onUploadProgress: e => onProgress?.(Math.round(((e.loaded ?? 0) / (e.total || 1)) * 100)) })),
}
export const notificationApi = {
  list: async (): Promise<AppNotification[]> => USE_MOCK ? (await mock()).notifMock.list() : d(api.get('/notifications')),
  read: async (id: string): Promise<void> => { if (USE_MOCK) return; await api.post(`/notifications/${encodeURIComponent(id)}/read`) },
}
