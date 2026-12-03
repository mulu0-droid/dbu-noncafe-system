import type { StaffRole } from './types'
// UI gating ONLY (which menu entries to show). The backend enforces every permission independently on each request.
// Source of truth: docs/ROLES_AND_PERMISSIONS.md. Keep this table in sync with it.
export type Area = 'applications' | 'settings' | 'accounts' | 'reports' | 'audit'
export const AREAS: Record<StaffRole, Area[]> = {
  CAFE_EMPLOYEE: ['applications'],
  CAFE_MANAGER: ['applications', 'settings', 'reports', 'audit'],
  FINANCE_EMPLOYEE: ['applications', 'reports'], // only if DBU enables Finance access; the backend answers 403 FEATURE_DISABLED otherwise
  ICT_ADMIN: ['accounts', 'settings', 'audit'],   // settings: read-only. No applications, no documents.
}
export const canAccess = (role: StaffRole | undefined, area: Area): boolean => !!role && (AREAS[role] ?? []).includes(area)
export const homeFor = (role: StaffRole): string => canAccess(role, 'applications') ? '/staff/applications' : '/staff/accounts'
export const canEditSettings = (role: StaffRole | undefined) => role === 'CAFE_MANAGER'
