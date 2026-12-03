import { Link } from 'react-router-dom'
import { useQuery } from '@tanstack/react-query'
import { registrationApi } from '../../api/services'
import { Check } from 'lucide-react'
import { Card } from '../../components/ui'
import { useAuth } from '../../auth/useAuth'
import { useI18n, type Key } from '../../i18n'
const stages: Key[] = ['stage.1', 'stage.2', 'stage.3', 'stage.4', 'stage.5', 'stage.6']
export default function Dashboard() {
  const { user } = useAuth(); const { t } = useI18n(); const mine = useQuery({ queryKey: ['my-registration'], queryFn: registrationApi.mine, retry: false }); const st = mine.data?.status
  const done = st === 'APPROVED' || st === 'REJECTED' ? 6 : st ? 4 : 2 // stages 1-2 after sign-in; 3-4 once submitted; 5-6 when decided
  return <div className="space-y-6"><h1 className="font-display text-3xl font-bold text-navy">{t('dash.welcome', { name: user?.name ?? '' })}</h1>
    <Card><h2 className="font-semibold">{t('dash.progress')}</h2><ol className="mt-5 grid gap-4 md:grid-cols-6">{stages.map((s, i) =>
      <li key={s} className="flex items-center gap-3 md:flex-col md:items-start"><span className={`grid h-8 w-8 flex-none place-items-center rounded-full text-sm font-semibold ${i < done ? 'bg-teal text-white' : i === done ? 'border-2 border-brand text-brand' : 'bg-slate-100 text-muted'}`}>{i < done ? <Check className="h-4 w-4" /> : i + 1}</span>
        <span className={`text-sm ${i === done ? 'font-semibold' : 'text-muted'}`}>{t(s)}</span></li>)}</ol></Card>
    <Card><h2 className="font-semibold">{t('dash.next')}</h2><p className="mt-1 text-muted">{t('dash.nextBody')}</p>
      <Link to={st ? '/my-application' : '/eligibility'} className="mt-4 inline-block rounded-lg bg-brand px-4 py-2.5 text-sm font-semibold text-white hover:bg-blue-700">{st ? t('nav.myApplication') : t('dash.check')}</Link></Card></div>
}
