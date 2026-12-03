import { Link } from 'react-router-dom'
import { Check } from 'lucide-react'
import { Button, Card } from '../../components/ui'
import { useI18n } from '../../i18n'
import { BlockedCard, effectiveStatus, useEligibility } from './eligibilityShared'
// Landing page after OTP verification (workflow step 10-12). Eligibility is decided by the backend; this page only displays the result.
export default function Eligibility() {
  const { t } = useI18n(); const q = useEligibility()
  if (q.isLoading) return <p className="text-muted" role="status">{t('elig.checking')}</p>
  const st = effectiveStatus(q)
  if (st !== 'ELIGIBLE') return <div className="mx-auto max-w-2xl space-y-4"><BlockedCard status={st} reason={q.data?.reason} />
    {(st === 'UNAVAILABLE' || st === 'PERIOD_CLOSED') && <Button variant="secondary" loading={q.isFetching} onClick={() => q.refetch()}>{t('elig.retry')}</Button>}</div>
  return <Card className="mx-auto max-w-2xl"><h1 className="font-display text-2xl font-bold text-navy">{t('elig.title')}</h1>
    <p className="mt-3 flex items-center gap-2 font-semibold text-teal"><Check className="h-5 w-5 flex-none" aria-hidden />{t('elig.okTitle')}</p>
    <p className="mt-1 text-muted">{t('elig.okBody')}</p>
    <Link to="/apply" className="mt-5 inline-block rounded-lg bg-brand px-4 py-2.5 text-sm font-semibold text-white hover:bg-blue-700">{t('elig.continue')}</Link></Card>
}
