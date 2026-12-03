import { forwardRef, useId, ButtonHTMLAttributes, InputHTMLAttributes, ReactNode } from 'react'
import { Loader2 } from 'lucide-react'
import type { AppStatus } from '../types'
import { useI18n } from '../i18n'
const cx = (...c: (string | false | undefined)[]) => c.filter(Boolean).join(' ')
export function Button({ variant = 'primary', loading, className, children, ...p }: ButtonHTMLAttributes<HTMLButtonElement> & { variant?: 'primary' | 'secondary' | 'ghost'; loading?: boolean }) {
  const v = { primary: 'bg-brand text-white hover:bg-blue-700', secondary: 'bg-white border border-slate-300 text-ink hover:bg-slate-50', ghost: 'text-muted hover:bg-slate-100' }[variant]
  return <button {...p} disabled={p.disabled || loading} className={cx('inline-flex items-center justify-center gap-2 rounded-lg px-4 py-2.5 text-center text-sm font-semibold transition-colors disabled:opacity-50', v, className)}>
    {loading && <Loader2 className="h-4 w-4 flex-none animate-spin" aria-hidden />}{children}</button>
}
export const Input = forwardRef<HTMLInputElement, InputHTMLAttributes<HTMLInputElement> & { label: string; error?: string; hint?: string }>(
  ({ label, error, hint, id, ...p }, ref) => { const generatedId = useId(); const i = id ?? p.name ?? generatedId
    return <div><label htmlFor={i} className="mb-1.5 block text-sm font-semibold">{label}</label>
      <input ref={ref} id={i} aria-invalid={!!error} aria-describedby={[error && i + '-e', hint && i + '-d'].filter(Boolean).join(' ') || undefined} {...p} className={cx('w-full rounded-lg border bg-white px-3.5 py-2.5 text-sm', error ? 'border-red-500' : 'border-slate-300')} />
      {error && <p id={i + '-e'} className="mt-1.5 text-sm text-red-600" role="alert">{error}</p>}
      {hint && <p id={i + '-d'} className="mt-1.5 text-sm text-muted">{hint}</p>}</div> })
export const Card = ({ children, className }: { children: ReactNode; className?: string }) =>
  <div className={cx('rounded-xl border border-slate-200 bg-white p-6 shadow-sm', className)}>{children}</div>
const badge: Record<AppStatus, string> = { PENDING: 'bg-amber-50 text-amber-800', CORRECTION_REQUIRED: 'bg-orange-50 text-orange-800', APPROVED: 'bg-teal/10 text-teal', REJECTED: 'bg-red-50 text-red-700' }
export const StatusBadge = ({ status }: { status: AppStatus }) => { const { t } = useI18n()
  return <span className={cx('rounded-full px-2.5 py-1 text-xs font-semibold', badge[status])}>{t(`status.${status}`)}</span> }
export const Logo = ({ light }: { light?: boolean }) => { const { t } = useI18n(); return <span className="flex min-w-0 items-center gap-2.5">
    <img src="/dbu-logo.png" width={57} height={40} alt={t('logo.alt')} className="h-10 w-auto flex-none" />
    <span className="min-w-0 leading-tight">
      <span className={cx('block truncate text-[11px] font-semibold sm:text-xs', light ? 'text-white/80' : 'text-muted')}>{t('app.univ')}</span>
      <span className={cx('block font-display text-sm font-bold sm:truncate sm:text-lg', light ? 'text-white' : 'text-navy')}>{t('app.name')}</span></span></span> }

