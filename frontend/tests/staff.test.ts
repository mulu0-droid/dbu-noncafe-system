// PURE-LOGIC tests of the staff portal helpers (no backend, no DOM). NOT YET EXECUTED by the author.
import { describe, expect, it } from 'vitest'
import { AREAS, canAccess, canEditSettings, homeFor } from '../src/staff/permissions'
import { parseSections } from '../src/staff/terms'
import { staffMessage } from '../src/staff/api'
import type { StaffRole } from '../src/staff/types'

describe('staff menu permissions (UI gating only; the backend enforces the real rules)', () => {
  it('ICT admin cannot reach applications; employees cannot reach settings, accounts, reports or audit', () => {
    expect(canAccess('ICT_ADMIN', 'applications')).toBe(false)
    expect(canAccess('ICT_ADMIN', 'accounts')).toBe(true)
    for (const area of ['settings', 'accounts', 'reports', 'audit'] as const) expect(canAccess('CAFE_EMPLOYEE', area)).toBe(false)
    expect(canAccess('CAFE_EMPLOYEE', 'applications')).toBe(true)
  })
  it('only the manager sees applications, settings, reports and audit together', () => {
    expect(AREAS.CAFE_MANAGER).toEqual(['applications', 'settings', 'reports', 'audit'])
  })
  it('finance sees applications and reports only; accounts are ICT only', () => {
    expect(AREAS.FINANCE_EMPLOYEE).toEqual(['applications', 'reports'])
    for (const r of ['CAFE_EMPLOYEE', 'CAFE_MANAGER', 'FINANCE_EMPLOYEE'] as StaffRole[]) expect(canAccess(r, 'accounts')).toBe(false)
  })
  it('only the manager may edit settings; ICT admin reads them', () => {
    expect(canEditSettings('CAFE_MANAGER')).toBe(true)
    expect(canEditSettings('ICT_ADMIN')).toBe(false)
    expect(canAccess('ICT_ADMIN', 'settings')).toBe(true)
    expect(canEditSettings(undefined)).toBe(false)
  })
  it('each role lands on a page it may open', () => {
    for (const role of Object.keys(AREAS) as StaffRole[]) {
      const area = homeFor(role) === '/staff/accounts' ? 'accounts' : 'applications'
      expect(canAccess(role, area)).toBe(true)
    }
  })
  it('an unknown role gets nothing', () => { expect(canAccess('STUDENT' as StaffRole, 'applications')).toBe(false) })
})

describe('terms editor format', () => {
  it('"# " starts a section, other lines are paragraphs', () => {
    expect(parseSections('# 1. Scope\nFirst.\nSecond.\n\n# 2. Duties\nThird.')).toEqual([
      { heading: '1. Scope', paragraphs: ['First.', 'Second.'] }, { heading: '2. Duties', paragraphs: ['Third.'] }])
  })
  it('text before any heading becomes an untitled section; blank input gives nothing', () => {
    expect(parseSections('Just text')).toEqual([{ paragraphs: ['Just text'] }])
    expect(parseSections('  \n \n')).toEqual([])
  })
})

describe('staffMessage', () => {
  const err = (status: number, code?: string, message?: string) => ({ response: { status, data: { code, message } } })
  it('maps known codes to fixed text', () => {
    expect(staffMessage(err(401, 'INVALID_CREDENTIALS'))).toMatch(/not correct/)
    expect(staffMessage(err(403, 'FEATURE_DISABLED'))).toMatch(/not enabled/)
  })
  it('rate limit, offline and server errors have their own messages', () => {
    expect(staffMessage(err(429))).toMatch(/Too many/)
    expect(staffMessage({})).toMatch(/could not be reached/)
    expect(staffMessage(err(503))).toMatch(/unavailable/)
  })
  it('shows the backend fixed text for other 4xx errors, never for 5xx', () => {
    expect(staffMessage(err(422, 'VALIDATION_ERROR', 'A reason is required.'))).toBe('A reason is required.')
    expect(staffMessage(err(500, 'INTERNAL_ERROR', 'secret stack trace'))).not.toMatch(/secret/)
  })
})
