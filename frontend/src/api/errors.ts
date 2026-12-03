// Backend `message`/stack/body text is NEVER shown. Only the status and an optional `code` pick a message key; text lives in i18n/.
import type { Key } from '../i18n/en'
import { en } from '../i18n/en'
export class SessionNotEstablished extends Error { constructor() { super('SESSION_NOT_ESTABLISHED') } }
export const retryAfter = (e: any): number => Number(e?.response?.data?.retryAfterSeconds ?? e?.response?.headers?.['retry-after'] ?? 0) || 0
export interface ErrInfo { key: Key; params?: Record<string, string | number> }
export const timeKey = (s: number): ErrInfo => s >= 60 ? { key: 'time.min', params: { n: Math.ceil(s / 60) } } : { key: 'time.sec', params: { n: s } }
export function errorInfo(e: any): ErrInfo {
  if (e instanceof SessionNotEstablished) return { key: 'err.SESSION_NOT_ESTABLISHED' }
  const r = e?.response; const code = r?.data?.code; const ck = `err.${code}` as Key
  if (r?.status === 429) return retryAfter(e) ? { key: 'err.rate', params: { time: '' + retryAfter(e) } } : { key: 'err.rateNoTime' } // `time` filled by useErrMsg
  if (code && ck in en) return { key: ck }
  if (!r) return { key: 'err.offline' }
  if (r.status === 401) return { key: 'err.401' }
  if (r.status === 403) return { key: 'err.403' }
  if (r.status >= 500) return { key: 'err.5xx' }
  return { key: 'err.generic' }
}
