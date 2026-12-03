import { useCallback } from 'react'
import { useI18n } from '../i18n'
import { errorInfo, retryAfter, timeKey } from './errors'
/** Turns any thrown API error into a translated, safe, user-facing message. */
export function useErrMsg() {
  const { t } = useI18n()
  return useCallback((e: unknown) => { const i = errorInfo(e)
    if (i.key === 'err.rate') { const tk = timeKey(retryAfter(e)); return t('err.rate', { time: t(tk.key, tk.params) }) }
    return t(i.key, i.params) }, [t])
}
