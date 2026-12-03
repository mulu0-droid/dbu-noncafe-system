// Types of the staff API (mirror of the backend DTOs). English-only portal.
export type StaffRole = 'CAFE_EMPLOYEE' | 'CAFE_MANAGER' | 'FINANCE_EMPLOYEE' | 'ICT_ADMIN'
export interface StaffMe { id: string; username: string; displayName: string; role: StaffRole; mustChangePassword: boolean }
export interface MfaStarted { mfaRequired: boolean; expiresInSeconds: number; resendAfterSeconds: number }
export interface Page<T> { items: T[]; page: number; size: number; total: number }
export type RegStatus = 'PENDING' | 'CORRECTION_REQUIRED' | 'APPROVED' | 'REJECTED'
export interface QueueItem { id: string; reference: string; studentId: string; studentName: string; department: string; status: RegStatus; cafeAccess: string; bankVerification: string; submittedAt: string }
export interface Capabilities { canRequestCorrection: boolean; canDecide: boolean; canRetrySync: boolean; canSetBank: boolean; canViewDocuments: boolean }
export interface Detail {
  id: string; reference: string; studentId: string; studentName: string; department: string; faculty: string; academicYear: number | null
  status: RegStatus; cafeAccess: string; bankVerification: string; network: string; phone: string; bankAccount: string; termsVersion: number
  termsAcceptedAt: string; submittedAt: string; correctionReason?: string; decisionReason?: string; decidedBy?: string; decidedAt?: string; decidedUnderDelegation: boolean
  documents: { id: string; name: string; type: string; sizeBytes: number }[]
  history: { from?: string; to: string; actorType: string; actorId: string; reason?: string; at: string }[]
  sync: { status: string; attempts: number; lastError?: string; nextAttemptAt: string } | null
  capabilities: Capabilities
}
export interface Period { id: string; name: string; semesterLabel: string; opensAt: string; closesAt: string; open: boolean }
export interface Rules { allowedAcademicStatuses: string[]; allowedRegistrationStatuses: string[]; minAcademicYear: number | null; maxAcademicYear: number | null; version: number; updatedBy?: string; updatedAt?: string }
export interface TermsSection { heading?: string; paragraphs: string[] }
export interface TermsVersionRow { version: string; title: string; sections: TermsSection[] }
export interface Delegation { id: string; delegateId: string; delegateName: string; reason: string; validFrom: string; validUntil: string; revoked: boolean; active: boolean }
export interface StaffRow { id: string; username: string; displayName: string; email: string; role: StaffRole; enabled: boolean; locked: boolean; lastLoginAt?: string }
export interface StaffCreated { staff: StaffRow; temporaryPassword: string }
export interface AuditEntry { id: number; at: string; actorType: string; actorId: string; action: string; outcome: string; detail?: string; targetType?: string; targetId?: string }
export interface ReportRow { id: string; periodId: string; periodName: string; generatedBy: string; generatedAt: string; rowCount: number; status: 'GENERATED' | 'SUBMITTED'; submittedBy?: string; submittedAt?: string; note?: string }
export interface ReportDetail { report: ReportRow; headers: string[]; previewRows: string[][] }
