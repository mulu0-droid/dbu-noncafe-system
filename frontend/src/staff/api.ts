import { api } from '../api/client'
import type * as T from './types'
const d = <X,>(p: Promise<{ data: X }>) => p.then(r => r.data)
const save = (blob: Blob, name: string) => { const url = URL.createObjectURL(blob); const a = document.createElement('a'); a.href = url; a.download = name; document.body.appendChild(a); a.click(); a.remove(); URL.revokeObjectURL(url) }
const download = async (url: string, name: string) => { const r = await api.get(url, { responseType: 'blob', timeout: 120_000 }); save(r.data as Blob, name) }
// Staff messages: the backend's own fixed texts are safe to show to staff (they never contain personal data).
export const staffMessage = (e: any): string => {
  const r = e?.response; const code = r?.data?.code as string | undefined
  if (!r) return 'The server could not be reached. Check your connection.'
  if (r.status === 429) return 'Too many attempts. Please wait and try again.'
  const map: Record<string, string> = { INVALID_CREDENTIALS: 'Username or password is not correct.', OTP_INVALID: 'The code is not valid.', OTP_EXPIRED: 'The code has expired. Sign in again.', OTP_USED: 'The code was already used.',
    FORBIDDEN: 'You are not allowed to do this.', FEATURE_DISABLED: 'This feature is not enabled yet.', PASSWORD_CHANGE_REQUIRED: 'Change your password first.', EMAIL_SERVICE_UNAVAILABLE: 'The code email could not be sent. Try again.' }
  if (code && map[code]) return map[code]
  if (typeof r.data?.message === 'string' && r.status < 500) return r.data.message
  return r.status >= 500 ? 'The service is unavailable right now. Try again shortly.' : 'The request could not be completed.'
}
export const staffApi = {
  me: () => d<T.StaffMe>(api.get('/staff/me')),
  login: (username: string, password: string) => d<T.MfaStarted>(api.post('/staff/auth/login', { username, password })),
  verify: (username: string, code: string) => d<T.StaffMe>(api.post('/staff/auth/verify', { username, code })),
  logout: () => api.post('/staff/auth/logout'),
  changePassword: (currentPassword: string, newPassword: string) => api.post('/staff/me/password', { currentPassword, newPassword }),
  queue: (p: { status?: string; q?: string; page: number }) => d<T.Page<T.QueueItem>>(api.get('/admin/registrations', { params: { status: p.status || undefined, q: p.q || undefined, page: p.page, size: 20 } })),
  detail: (id: string) => d<T.Detail>(api.get(`/admin/registrations/${id}`)),
  requestCorrection: (id: string, reason: string) => d<T.Detail>(api.post(`/admin/registrations/${id}/request-correction`, { reason })),
  decide: (id: string, decision: 'APPROVE' | 'REJECT', reason?: string) => d<T.Detail>(api.patch(`/admin/registrations/${id}/decision`, { decision, reason })),
  retrySync: (id: string) => d<T.Detail>(api.post(`/admin/registrations/${id}/sync/retry`)),
  setBank: (id: string, outcome: string) => d<T.Detail>(api.patch(`/admin/registrations/${id}/bank-verification`, { outcome })),
  downloadDocument: (id: string, docId: string, name: string) => download(`/admin/registrations/${id}/documents/${docId}`, name),
  periods: () => d<T.Period[]>(api.get('/admin/periods')),
  createPeriod: (b: { name: string; semesterLabel: string; opensAt: string; closesAt: string }) => d<T.Period>(api.post('/admin/periods', b)),
  closePeriod: (id: string) => d<T.Period>(api.post(`/admin/periods/${id}/close`)),
  rules: () => d<T.Rules>(api.get('/admin/eligibility-rules')),
  saveRules: (b: { allowedAcademicStatuses: string[]; allowedRegistrationStatuses: string[]; minAcademicYear: number | null; maxAcademicYear: number | null }) => d<T.Rules>(api.put('/admin/eligibility-rules', b)),
  terms: () => d<T.TermsVersionRow[]>(api.get('/admin/terms')),
  publishTerms: (title: string, sections: T.TermsSection[]) => d<T.TermsVersionRow>(api.post('/admin/terms', { title, sections })),
  delegations: () => d<T.Delegation[]>(api.get('/admin/delegations')),
  employees: () => d<{ id: string; displayName: string }[]>(api.get('/admin/delegations/employees')),
  grantDelegation: (delegateId: string, reason: string, validUntil: string) => d<T.Delegation>(api.post('/admin/delegations', { delegateId, reason, validUntil })),
  revokeDelegation: (id: string) => api.delete(`/admin/delegations/${id}`),
  staff: () => d<T.StaffRow[]>(api.get('/admin/staff')),
  createStaff: (b: { username: string; email: string; displayName: string; role: string }) => d<T.StaffCreated>(api.post('/admin/staff', b)),
  updateStaff: (id: string, b: { enabled?: boolean; role?: string }) => d<T.StaffRow>(api.patch(`/admin/staff/${id}`, b)),
  resetPassword: (id: string) => d<T.StaffCreated>(api.post(`/admin/staff/${id}/reset-password`)),
  audit: (p: { action?: string; actor?: string; page: number }) => d<T.Page<T.AuditEntry>>(api.get('/admin/audit', { params: { action: p.action || undefined, actor: p.actor || undefined, page: p.page, size: 50 } })),
  reports: () => d<T.ReportRow[]>(api.get('/admin/reports')),
  generateReport: (periodId: string) => d<T.ReportRow>(api.post('/admin/reports', { periodId })),
  report: (id: string) => d<T.ReportDetail>(api.get(`/admin/reports/${id}`)),
  downloadReport: (id: string, kind: 'excel' | 'pdf') => download(`/admin/reports/${id}/${kind}`, `non-cafe-report.${kind === 'excel' ? 'xlsx' : 'pdf'}`),
  submitReport: (id: string, note: string) => d<T.ReportRow>(api.post(`/admin/reports/${id}/submit`, { note })),
  demoCafe: () => d<{ failing: boolean; totalCalls: number; distinctBlocks: number }>(api.get('/admin/demo/cafe')),
  demoCafeOutage: (enabled: boolean) => d<{ failing: boolean }>(api.put('/admin/demo/cafe-outage', { enabled })),
}
