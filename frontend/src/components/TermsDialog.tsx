import { useEffect, useRef, useState } from 'react'
import { X } from 'lucide-react'
import { Button } from './ui'
import { LanguageSwitcher, useI18n } from '../i18n'
import type { Terms } from '../types'
// All text is rendered as plain React text (no HTML), so policy content cannot inject markup.
// The language switch here is the app-wide switch: reading Terms in Amharic and the rest of the page in Amharic stay consistent.
export default function TermsDialog({ terms, onAccept, onClose }: { terms: Terms; onAccept: () => void; onClose: () => void }) {
  const { t, lang } = useI18n(); const [agree, setAgree] = useState(false) // never preselected
  const ref = useRef<HTMLDivElement>(null)
  const body = terms.translations?.[lang] ?? (lang === 'en' ? terms : null) // null = this language isn't published
  const shown = body ?? terms.translations?.en ?? terms
  useEffect(() => {
    ref.current?.focus(); document.body.style.overflow = 'hidden'
    const k = (e: KeyboardEvent) => { if (e.key === 'Escape') onClose() }
    window.addEventListener('keydown', k); return () => { window.removeEventListener('keydown', k); document.body.style.overflow = '' }
  }, [])
  return <div className="fixed inset-0 z-50 grid place-items-center bg-navy/60 p-3" onMouseDown={e => { if (e.target === e.currentTarget) onClose() }}>
    <div ref={ref} tabIndex={-1} role="dialog" aria-modal="true" aria-labelledby="terms-title" className="flex max-h-[90vh] w-full max-w-2xl flex-col rounded-xl bg-white shadow-xl outline-none">
      <div className="flex items-start justify-between gap-3 border-b px-5 py-4"><div className="min-w-0">
        <h2 id="terms-title" className="font-display text-xl font-bold text-navy">{shown.title ?? t('terms.heading')}</h2>
        <p className="text-sm text-muted">{t('terms.version', { v: terms.version })}</p></div>
        <div className="flex flex-none items-center gap-2"><LanguageSwitcher /><button aria-label={t('terms.close')} onClick={onClose} className="rounded p-1 hover:bg-slate-100"><X className="h-5 w-5" /></button></div></div>
      <div className="overflow-y-auto px-5 py-4" tabIndex={0}>
        {!body && <p role="status" className="mb-4 rounded-lg bg-amber-50 p-3 text-sm text-amber-800">{t('terms.langMissing')}</p>}
        {shown.sections.map((s, i) => <section key={i} className="mb-5">{s.heading && <h3 className="mb-1 font-semibold">{s.heading}</h3>}
          {s.paragraphs.map((p, j) => <p key={j} className="mb-2 whitespace-pre-line text-sm leading-relaxed">{p}</p>)}</section>)}
        <div className="mt-6 border-t pt-4"><label className="flex items-start gap-2 text-sm font-semibold"><input type="checkbox" className="mt-1" checked={agree} onChange={e => setAgree(e.target.checked)} />{t('terms.agree')}</label>
          <div className="mt-4 flex flex-wrap gap-2"><Button disabled={!agree} onClick={onAccept}>{t('terms.accept')}</Button><Button variant="secondary" onClick={onClose}>{t('terms.closeBtn')}</Button></div></div></div></div></div>
}
