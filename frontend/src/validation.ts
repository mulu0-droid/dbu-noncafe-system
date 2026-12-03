// Strict format rules for CBE account numbers and Ethiopian mobile numbers.
// FORMAT ONLY: these checks do not prove an account exists or belongs to the student.
// Bank ownership is verified separately by Finance. The backend repeats every rule.
// Functions return i18n KEYS (translated at render time), never display text.
import type { Key } from './i18n/en'
export type MobileNetwork = 'ETHIO_TELECOM' | 'SAFARICOM'
export const NETWORKS: Record<MobileNetwork, { prefix: string; placeholder: string }> = {
  ETHIO_TELECOM: { prefix: '09', placeholder: '09XXXXXXXX' }, SAFARICOM: { prefix: '07', placeholder: '07XXXXXXXX' } }
export const CBE_PLACEHOLDER = '1000XXXXXXXXX' // format pattern only, never a real account number

export function cbeAccountError(v: string): Key | null {
  if (!v) return 'val.cbe.required'
  if (!/^\d+$/.test(v)) return 'val.cbe.digits'
  if (v.length !== 13) return 'val.cbe.length'
  if (!v.startsWith('1000')) return 'val.cbe.prefix'
  return null
}
export function phoneError(v: string, network?: MobileNetwork | ''): Key | null {
  if (!v) return 'val.phone.required'
  if (!/^\d+$/.test(v)) return 'val.phone.digits'
  if (v.length !== 10) return 'val.phone.length'
  if (network) { if (!v.startsWith(NETWORKS[network].prefix)) return `val.phone.prefix.${network}` }
  else if (!/^0[79]/.test(v)) return 'val.phone.prefixAny'
  return null
}
