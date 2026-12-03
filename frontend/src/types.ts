import type { Lang } from './i18n'
export type Role = 'STUDENT'
export interface User { id: string; name: string; role: Role }
export interface Student extends User { universityId: string; department: string; year?: number; maskedEmail?: string }
export type EligibilityStatus = 'ELIGIBLE' | 'NOT_ELIGIBLE' | 'PERIOD_CLOSED' | 'UNAVAILABLE' | 'EXISTING_APPLICATION'
export interface Eligibility { status: EligibilityStatus; reason?: string }
export interface TermsText { title?: string; sections: { heading?: string; paragraphs: string[] }[] }
// `version` is language-independent (acceptance is recorded per version). Top-level title/sections are the default (English) text;
// `translations` is OPTIONAL and must be confirmed with the backend team (see report).
export interface Terms extends TermsText { version: string; translations?: Partial<Record<Lang, TermsText>> }
export type BankVerification = 'VERIFIED' | 'FINANCE_REVIEW' | 'NAME_MISMATCH'
export interface SubmitResult { reference: string; bankVerification: BankVerification }
export type AppStatus = 'PENDING' | 'CORRECTION_REQUIRED' | 'APPROVED' | 'REJECTED'

// --- Added for My application / Notifications (backend: GET /registrations/me, GET /notifications) ---
export type CafeAccess = 'ALLOWED' | 'DENIED' | 'UPDATE_PENDING' | 'UPDATE_FAILED'
export interface MyRegistration {
  reference: string; status: AppStatus; submittedAt: string; bankVerification: 'VERIFIED' | 'FINANCE_REVIEW' | 'NAME_MISMATCH'
  cafeAccess: CafeAccess; network: string; phoneMasked: string; bankMasked: string; correctionReason?: string; decisionReason?: string
  documents: { name: string; type: string; sizeBytes: number }[]; history: { status: AppStatus; at: string; reason?: string }[]
}
export interface AppNotification { id: string; type: string; reference?: string; createdAt: string; read: boolean }
