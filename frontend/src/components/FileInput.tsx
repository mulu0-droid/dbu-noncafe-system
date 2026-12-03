import { useRef, useState } from 'react'
import { Upload, X } from 'lucide-react'
import { useI18n, type Key } from '../i18n'
// PLACEHOLDER RULES until DBU confirms them. The backend must re-validate type (by content), size, count, and scan files.
export const UPLOAD_RULES = { types: { 'application/pdf': ['pdf'], 'image/jpeg': ['jpg', 'jpeg'], 'image/png': ['png'] } as Record<string, string[]>, maxBytes: 5 * 1024 * 1024, maxFiles: 3 }
export function validateFile(f: File): Key | null {
  const ext = f.name.split('.').pop()?.toLowerCase() ?? ''
  if (!UPLOAD_RULES.types[f.type]?.includes(ext)) return 'file.type'
  if (f.size === 0) return 'file.empty'
  if (f.size > UPLOAD_RULES.maxBytes) return 'file.size'
  return null
}
export default function FileInput({ files, onChange, disabled, progress }: { files: File[]; onChange: (f: File[]) => void; disabled?: boolean; progress?: number }) {
  const { t } = useI18n(); const ref = useRef<HTMLInputElement>(null); const [err, setErr] = useState<{ key: Key; name?: string } | null>(null)
  const add = (list: FileList | null) => {
    const next = [...files]; setErr(null)
    for (const f of Array.from(list ?? [])) { const e = validateFile(f); if (e) { setErr({ key: e, name: f.name }); continue }
      if (next.length >= UPLOAD_RULES.maxFiles) { setErr({ key: 'file.max' }); break } next.push(f) }
    onChange(next); if (ref.current) ref.current.value = ''
  }
  return <div><span className="mb-1.5 block text-sm font-semibold">{t('file.label')}</span>
    <input ref={ref} id="docs" type="file" className="sr-only" multiple accept=".pdf,.jpg,.jpeg,.png" disabled={disabled} onChange={e => add(e.target.files)} />
    <label htmlFor="docs" className="flex cursor-pointer items-center gap-2 rounded-lg border border-dashed border-slate-300 bg-white px-4 py-5 text-sm text-muted hover:border-brand"><Upload className="h-4 w-4 flex-none" aria-hidden /><span>{t('file.choose')} {t('file.rules')}</span></label>
    {err && <p role="alert" className="mt-1.5 text-sm text-red-600">{err.name ? `${err.name}: ` : ''}{t(err.key)}</p>}
    <ul className="mt-2 space-y-1.5">{files.map((f, i) => <li key={f.name + i} className="flex items-center justify-between gap-2 rounded-lg bg-slate-50 px-3 py-2 text-sm">
      <span className="min-w-0 truncate">{f.name} <span className="text-muted">({Math.ceil(f.size / 1024)} KB)</span></span>
      <button type="button" aria-label={t('file.remove', { name: f.name })} disabled={disabled} onClick={() => onChange(files.filter((_, j) => j !== i))}><X className="h-4 w-4" /></button></li>)}</ul>
    {!!progress && progress < 100 && <div className="mt-2 h-1.5 rounded bg-slate-200" role="progressbar" aria-valuenow={progress}><div className="h-full rounded bg-brand" style={{ width: `${progress}%` }} /></div>}</div>
}
