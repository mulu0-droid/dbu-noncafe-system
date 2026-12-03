// FICTIONAL SAMPLE DATA. Loaded only when VITE_USE_MOCK !== 'false' (never part of a production build).
// Every behaviour here simulates what the real backend/Registrar would do; it proves nothing about the real services.
import { cbeAccountError, phoneError } from '../validation'
import type { Eligibility, EligibilityStatus, Student, Terms, SubmitResult, MyRegistration, AppNotification } from '../types'
const wait = <T,>(v: T, ms = 400) => new Promise<T>(r => setTimeout(() => r(v), ms))
const err = (status: number, code: string, extra = {}) => Promise.reject({ response: { status, data: { code, ...extra } } })
export const mockConfig = { otpTtlSeconds: 120, latencyMs: 400, resendAfterSeconds: 30 }
interface Scenario { student: Student; elig: EligibilityStatus; hasEmail: boolean; reason?: string }
const mk = (n: number, name: string, department: string, year: number): Student => ({ id: 's' + n, universityId: `DBU140000${n}`, name, role: 'STUDENT', department, year, maskedEmail: 's••••••@u••••••.example' })
// Demo IDs (code 123456 for all with an email). Anything else behaves like an unknown ID.
const scenarios: Record<string, Scenario> = {
  DBU1400001: { student: mk(1, 'Sample Student', 'Computer Science', 3), elig: 'ELIGIBLE', hasEmail: true },
  DBU1400002: { student: mk(2, 'Sample Ineligible', 'Mathematics', 2), elig: 'NOT_ELIGIBLE', hasEmail: true, reason: 'Sample reason: academic status.' },
  DBU1400003: { student: mk(3, 'Sample Closed', 'Physics', 1), elig: 'PERIOD_CLOSED', hasEmail: true },
  DBU1400004: { student: mk(4, 'Sample Applied', 'Biology', 4), elig: 'EXISTING_APPLICATION', hasEmail: true },
  DBU1400005: { student: mk(5, 'Sample Unavailable', 'Chemistry', 2), elig: 'UNAVAILABLE', hasEmail: true },
  DBU1400006: { student: mk(6, 'Sample NoEmail', 'History', 2), elig: 'ELIGIBLE', hasEmail: false },
}
const SK = 'mock-session'
const state = { attempts: new Map<string, number>(), used: new Set<string>(), issuedAt: new Map<string, number>(), submitted: new Map<string, string>(), keys: new Map<string, string>() }
export const mockReset = () => { state.attempts.clear(); state.used.clear(); state.issuedAt.clear(); state.submitted.clear(); state.keys.clear(); mockConfig.otpTtlSeconds = 120; mockConfig.latencyMs = 400; mockConfig.resendAfterSeconds = 30 }
const sc = (id: string) => scenarios[id.toUpperCase()]
const issue = (id: string) => { state.used.delete(id.toUpperCase()); state.issuedAt.set(id.toUpperCase(), Date.now()) }
const startResult = (id: string) => ({ maskedEmail: sc(id)?.hasEmail === false ? undefined : 's••••••@u••••••.example', expiresInSeconds: mockConfig.otpTtlSeconds, resendAfterSeconds: mockConfig.resendAfterSeconds })
const current = () => { const id = sessionStorage.getItem(SK); return id ? sc(id) : undefined }
export const authMock = {
  // Same response shape for ANY id: the UI must not reveal whether an id exists.
  start: (id: string) => { issue(id); return wait(startResult(id), mockConfig.latencyMs) },
  verifyOtp: (id: string, code: string) => {
    const k = id.toUpperCase(), s = sc(k)
    if (state.used.has(k)) return err(400, 'OTP_USED')
    if ((state.attempts.get(k) ?? 0) >= 5) return err(429, 'RATE_LIMITED', { retryAfterSeconds: 60 })
    if (!s || !s.hasEmail || code !== '123456') { state.attempts.set(k, (state.attempts.get(k) ?? 0) + 1); return wait(null, mockConfig.latencyMs).then(() => err(400, 'OTP_INVALID')) }
    if (Date.now() - (state.issuedAt.get(k) ?? 0) > mockConfig.otpTtlSeconds * 1000) return err(400, 'OTP_EXPIRED')
    state.used.add(k); state.attempts.delete(k); sessionStorage.setItem(SK, k) // mock-only flag, not a credential
    return wait(s.student, mockConfig.latencyMs) },
  resendOtp: (id: string) => { issue(id); return wait(startResult(id), mockConfig.latencyMs) },
  logout: () => { sessionStorage.removeItem(SK); return wait(null, 100) },
  me: () => { const s = current(); return s ? wait(s.student, 100) : err(401, 'UNAUTHENTICATED') },
}
const enText = { title: 'Non-Cafe Registration Terms and Conditions', sections: [
  { heading: 'Sample notice', paragraphs: ['This is sample text for development. It is not an official Debre Berhan University policy. The approved Terms and Conditions, and their approved Amharic translation, will replace it.'] },
  { heading: '1. Purpose', paragraphs: ['These sample terms describe how a student’s non-cafe registration application would be handled.'] },
  { heading: '2. Accuracy of information', paragraphs: ['The student confirms that the information and documents submitted are accurate and belong to the student.'] },
  { heading: '3. Official records', paragraphs: ['Name, university ID, and department are taken from the university’s records and cannot be changed in this application.'] },
  { heading: '4. Bank account', paragraphs: ['The student provides a Commercial Bank of Ethiopia account number. Finance verifies account ownership separately. A correctly formatted number does not prove ownership.'] },
  { heading: '5. Review and decision', paragraphs: ['The Cafe office reviews each application. An application may be approved, rejected, or returned for correction.'] },
  { heading: '6. Cafeteria access', paragraphs: ['Cafeteria access for an approved student is managed by the Cafe office.'] },
  { heading: '7. Personal data', paragraphs: ['The university uses the submitted information only for this registration process, as set out in the approved privacy policy.'] },
  { heading: '8. Changes to these terms', paragraphs: ['If the terms change, the student must read and accept the new version before submitting.'] }] }
const amText = { title: 'የኖን-ካፌ ምዝገባ ደንቦችና ሁኔታዎች', sections: [
  { heading: 'የናሙና ማስታወቂያ', paragraphs: ['ይህ ለልማት የተዘጋጀ የናሙና ጽሑፍ ነው። ኦፊሴላዊ የደብረ ብርሃን ዩኒቨርሲቲ ፖሊሲ አይደለም። በዩኒቨርሲቲው የጸደቁት ደንቦችና ሁኔታዎች እና የጸደቀው የአማርኛ ትርጉማቸው ይተካዋል።'] },
  { heading: '1. ዓላማ', paragraphs: ['እነዚህ የናሙና ደንቦች የተማሪ የኖን-ካፌ ምዝገባ ማመልከቻ እንዴት እንደሚስተናገድ ይገልጻሉ።'] },
  { heading: '2. የመረጃ ትክክለኛነት', paragraphs: ['ተማሪው ያቀረባቸው መረጃዎችና ሰነዶች ትክክለኛና የራሱ መሆናቸውን ያረጋግጣል።'] },
  { heading: '3. ኦፊሴላዊ መዝገብ', paragraphs: ['ስም፣ የዩኒቨርሲቲ መታወቂያ ቁጥር እና የትምህርት ክፍል ከዩኒቨርሲቲው መዝገብ የሚወሰዱ ሲሆን በዚህ ማመልከቻ ውስጥ ሊለወጡ አይችሉም።'] },
  { heading: '4. የባንክ ሂሳብ', paragraphs: ['ተማሪው የኢትዮጵያ ንግድ ባንክ ሂሳብ ቁጥር ያቀርባል። የሂሳቡን ባለቤትነት ፋይናንስ ራሱን ችሎ ያረጋግጣል። በትክክለኛ ቅርጸት የተጻፈ ቁጥር ባለቤትነትን አያረጋግጥም።'] },
  { heading: '5. ምርመራና ውሳኔ', paragraphs: ['የካፌ ጽሕፈት ቤት እያንዳንዱን ማመልከቻ ይመረምራል። ማመልከቻው ሊጸድቅ፣ ውድቅ ሊደረግ ወይም ለእርማት ሊመለስ ይችላል።'] },
  { heading: '6. የካፌ አገልግሎት መዳረሻ', paragraphs: ['የጸደቀ ተማሪ የካፌ አገልግሎት መዳረሻ በካፌ ጽሕፈት ቤት ይተዳደራል።'] },
  { heading: '7. የግል መረጃ', paragraphs: ['ዩኒቨርሲቲው የቀረበውን መረጃ በጸደቀው የግላዊነት ፖሊሲ መሠረት ለዚህ የምዝገባ ሂደት ብቻ ይጠቀማል።'] },
  { heading: '8. በደንቦቹ ላይ የሚደረጉ ለውጦች', paragraphs: ['ደንቦቹ ከተቀየሩ ተማሪው ከማስገባቱ በፊት አዲሱን ስሪት ማንበብና መቀበል አለበት።'] }] }
export const regMock = {
  eligibility: (): Promise<Eligibility> => { const s = current(); if (!s) return err(401, 'UNAUTHENTICATED')
    const k = s.student.universityId; return wait(state.submitted.has(k) ? { status: 'EXISTING_APPLICATION' } : { status: s.elig, reason: s.reason }, 200) },
  // PLACEHOLDER ONLY: not DBU policy. Real text, version, and updates come from the backend.
  terms: (): Promise<Terms> => wait({ version: 'sample-1', ...enText, translations: { en: enText, am: amText } }, 200),
  // Mock of the backend's independent re-validation. The real backend must do the same (see README).
  submit: (key: string, form?: FormData): Promise<SubmitResult> => {
    const s = current(); if (!s) return err(401, 'UNAUTHENTICATED'); const id = s.student.universityId
    const net = String(form?.get('network') ?? ''), phone = String(form?.get('phone') ?? ''), acct = String(form?.get('bankAccountNumber') ?? '')
    if (!form?.get('termsVersion')) return err(422, 'TERMS_REQUIRED')
    if (form.get('termsVersion') !== 'sample-1') return err(422, 'TERMS_OUTDATED')
    if (net !== 'ETHIO_TELECOM' && net !== 'SAFARICOM') return err(422, 'NETWORK_INVALID')
    if (phoneError(phone, net)) return err(422, 'PHONE_INVALID')
    if (cbeAccountError(acct)) return err(422, 'BANK_INVALID')
    if (s.elig === 'PERIOD_CLOSED') return err(409, 'PERIOD_CLOSED')
    if (s.elig === 'EXISTING_APPLICATION') return err(409, 'DUPLICATE')
    if (s.elig !== 'ELIGIBLE') return err(403, 'NOT_ELIGIBLE') // backend must re-check eligibility at submit; the UI gate is not enough
    if (state.keys.has(key)) return wait({ reference: state.keys.get(key)!, bankVerification: 'FINANCE_REVIEW' }, 300) // idempotent replay
    if (state.submitted.has(id)) return err(409, 'DUPLICATE')
    const reference = `NC-2026-${Math.floor(Math.random() * 9000 + 1000)}`; state.keys.set(key, reference); state.submitted.set(id, reference)
    return wait({ reference, bankVerification: 'FINANCE_REVIEW' }, 500) },
}

// --- My application / notifications (mock mode only; the real data comes from the backend) ---
export const mineMock = (): Promise<MyRegistration> => { const s = current(); if (!s) return err(401, 'UNAUTHENTICATED')
  const ref = state.submitted.get(s.student.universityId); if (!ref) return err(404, 'NOT_FOUND')
  const at = new Date().toISOString()
  return wait({ reference: ref, status: 'PENDING', submittedAt: at, bankVerification: 'FINANCE_REVIEW', cafeAccess: 'DENIED', network: 'ETHIO_TELECOM',
    phoneMasked: '09******00', bankMasked: '*********0000', documents: [{ name: 'document.pdf', type: 'PDF', sizeBytes: 1024 }], history: [{ status: 'PENDING', at }] }, 300) }
export const resubmitMock = (): Promise<SubmitResult> => err(409, 'INVALID_STATE')
export const notifMock = { list: (): Promise<AppNotification[]> => { const s = current(); const ref = s && state.submitted.get(s.student.universityId)
  return wait(ref ? [{ id: 'n1', type: 'SUBMITTED', reference: ref, createdAt: new Date().toISOString(), read: false }] : [], 200) } }
