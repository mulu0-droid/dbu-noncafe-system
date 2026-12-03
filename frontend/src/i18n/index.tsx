import { createContext, useCallback, useContext, useEffect, useMemo, useState, ReactNode } from 'react'
import { en, type Key } from './en'
import { am } from './am'
export type Lang = 'en' | 'am'
export const LANGS: Lang[] = ['en', 'am']
const dicts: Record<Lang, Record<Key, string>> = { en, am }
const STORE = 'dbu:lang' // UI preference only; not a credential, safe in localStorage
type Params = Record<string, string | number>
export type T = (k: Key, p?: Params) => string
interface Ctx { lang: Lang; setLang: (l: Lang) => void; t: T }
const I18n = createContext<Ctx>(null!)
const initial = (): Lang => { try { const s = localStorage.getItem(STORE); if (s === 'en' || s === 'am') return s } catch { /* storage blocked */ } return 'en' }
export function I18nProvider({ children }: { children: ReactNode }) {
  const [lang, setL] = useState<Lang>(initial)
  const setLang = useCallback((l: Lang) => { setL(l); try { localStorage.setItem(STORE, l) } catch { /* ignore */ } }, [])
  const t = useCallback<T>((k, p) => (dicts[lang][k] ?? en[k] ?? k).replace(/\{(\w+)\}/g, (_, n) => String(p?.[n] ?? `{${n}}`)), [lang])
  useEffect(() => { document.documentElement.lang = lang; document.title = dicts[lang]['app.title'] }, [lang])
  const v = useMemo(() => ({ lang, setLang, t }), [lang, setLang, t])
  return <I18n.Provider value={v}>{children}</I18n.Provider>
}
export const useI18n = () => useContext(I18n)
export function LanguageSwitcher({ className = '' }: { className?: string }) {
  const { lang, setLang, t } = useI18n()
  return <div role="group" aria-label={t('lang.label')} className={`inline-flex overflow-hidden rounded-lg border border-slate-300 bg-white text-sm font-semibold ${className}`}>
    {LANGS.map(l => <button key={l} type="button" lang={l} aria-label={l === 'am' ? 'አማርኛ' : 'English'} aria-pressed={lang === l} onClick={() => setLang(l)}
      className={`px-2.5 py-1.5 ${lang === l ? 'bg-brand text-white' : 'text-ink hover:bg-slate-50'}`}>{dicts[l][`lang.${l}`]}</button>)}</div>
}
export type { Key }
