import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router-dom'
import { Button, Card, StatusBadge } from '../../components/ui'
import { registrationApi } from '../../api/services'
import { useI18n, type Key } from '../../i18n'
// The student's own application, status, history and Cafe-access state. Everything comes from GET /registrations/me
// (ownership is taken from the session by the backend). Staff-only notes are never included by the backend.
export default function MyApplication() {
  const { t, lang } = useI18n()
  const q = useQuery({ queryKey: ['my-registration'], queryFn: registrationApi.mine, retry: false })
  if (q.isLoading) return <p className="text-muted" role="status">{t('common.loading')}</p>
  if ((q.error as any)?.response?.status === 404) return <Card className="mx-auto max-w-2xl"><h1 className="font-display text-2xl font-bold text-navy">{t('myapp.title')}</h1>
    <p className="mt-3 text-muted">{t('myapp.none')}</p>
    <Link to="/eligibility" className="mt-5 inline-block rounded-lg bg-brand px-4 py-2.5 text-sm font-semibold text-white hover:bg-blue-700">{t('myapp.start')}</Link></Card>
  if (q.isError || !q.data) return <Card className="mx-auto max-w-2xl"><h1 className="font-display text-2xl font-bold text-navy">{t('myapp.title')}</h1>
    <p role="alert" className="mt-3 text-red-600">{t('myapp.loadError')}</p><Button className="mt-4" variant="secondary" loading={q.isFetching} onClick={() => q.refetch()}>{t('myapp.retry')}</Button></Card>
  const r = q.data
  const when = (iso: string) => new Date(iso).toLocaleString(lang === 'am' ? 'am-ET' : 'en-GB')
  const row = (label: string, value: string) => <div><dt className="text-sm font-semibold">{label}</dt><dd className="break-words text-sm text-muted">{value}</dd></div>
  return <div className="mx-auto max-w-2xl space-y-4">
    <Card><div className="flex flex-wrap items-center justify-between gap-3"><h1 className="font-display text-2xl font-bold text-navy">{t('myapp.title')}</h1><StatusBadge status={r.status} /></div>
      <p className="mt-3">{t(r.status === 'APPROVED' ? 'myapp.approved' : r.status === 'REJECTED' ? 'myapp.rejected' : 'myapp.pending')}</p>
      {r.status === 'REJECTED' && r.decisionReason && <p className="mt-2 text-sm"><strong>{t('myapp.reason')}:</strong> {r.decisionReason}</p>}
      <dl className="mt-4 grid gap-3 sm:grid-cols-2">{row(t('myapp.reference'), r.reference)}{row(t('myapp.submitted'), when(r.submittedAt))}
        {row(t('myapp.network'), r.network === 'SAFARICOM' ? 'Safaricom' : 'Ethio Telecom')}{row(t('myapp.phone'), r.phoneMasked)}{row(t('myapp.bank'), r.bankMasked)}
        {row(t('myapp.bankv'), t(`myapp.bankv.${r.bankVerification}` as Key))}
        {r.status === 'APPROVED' && row(t('myapp.cafe'), t(`myapp.cafe.${r.cafeAccess}` as Key))}</dl></Card>
    {r.status === 'CORRECTION_REQUIRED' && <Card><h2 className="font-semibold text-amber-700">{t('myapp.correctionTitle')}</h2><p className="mt-1 text-muted">{t('myapp.correctionBody')}</p>
      {r.correctionReason && <p className="mt-2 rounded-lg bg-amber-50 p-3 text-sm"><strong>{t('myapp.reason')}:</strong> {r.correctionReason}</p>}
      <Link to="/apply?correct=1" className="mt-4 inline-block rounded-lg bg-brand px-4 py-2.5 text-sm font-semibold text-white hover:bg-blue-700">{t('myapp.update')}</Link></Card>}
    <Card><h2 className="font-semibold">{t('myapp.documents')}</h2><ul className="mt-2 list-disc pl-5 text-sm text-muted">{r.documents.map((d, i) => <li key={i} className="break-words">{d.name} ({d.type}, {Math.max(1, Math.round(d.sizeBytes / 1024))} KB)</li>)}</ul></Card>
    <Card><h2 className="font-semibold">{t('myapp.history')}</h2><ol className="mt-2 space-y-1 text-sm text-muted">{r.history.map((h, i) => <li key={i}>{when(h.at)}: {t(`status.${h.status}` as Key)}</li>)}</ol></Card>
  </div>
}
