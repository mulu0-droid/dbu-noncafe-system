import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link } from 'react-router-dom'
import { Button, Card } from '../../components/ui'
import { notificationApi } from '../../api/services'
import { useI18n, type Key } from '../../i18n'
// In-app notifications (submitted, correction requested, approved, rejected, Cafe access active). Text is chosen from `type`;
// backend wording is never shown.
const known = ['SUBMITTED', 'CORRECTION_REQUIRED', 'APPROVED', 'REJECTED', 'NON_CAFE_ACTIVE']
export default function Notifications() {
  const { t, lang } = useI18n(); const qc = useQueryClient()
  const q = useQuery({ queryKey: ['notifications'], queryFn: notificationApi.list })
  const read = useMutation({ mutationFn: notificationApi.read, onSuccess: () => qc.invalidateQueries({ queryKey: ['notifications'] }) })
  if (q.isLoading) return <p className="text-muted" role="status">{t('common.loading')}</p>
  if (q.isError) return <Card className="mx-auto max-w-2xl"><p role="alert" className="text-red-600">{t('myapp.loadError')}</p><Button className="mt-3" variant="secondary" onClick={() => q.refetch()}>{t('myapp.retry')}</Button></Card>
  const items = q.data ?? []
  return <Card className="mx-auto max-w-2xl"><h1 className="font-display text-2xl font-bold text-navy">{t('nav.notifications')}</h1>
    {items.length === 0 ? <p className="mt-3 text-muted">{t('notif.empty')}</p> : <ul className="mt-4 divide-y divide-slate-100">{items.map(n =>
      <li key={n.id} className="flex flex-wrap items-start justify-between gap-2 py-3"><div className="min-w-0"><p className={n.read ? 'text-muted' : 'font-semibold'}>{t((known.includes(n.type) ? `notif.${n.type}` : 'notif.other') as Key)}</p>
        <p className="text-xs text-muted">{new Date(n.createdAt).toLocaleString(lang === 'am' ? 'am-ET' : 'en-GB')}{n.reference ? ` · ${n.reference}` : ''}</p></div>
        {!n.read && <button className="text-sm text-brand underline" onClick={() => read.mutate(n.id)}>{t('notif.markRead')}</button>}</li>)}</ul>}
    <Link to="/my-application" className="mt-4 inline-block text-sm text-brand underline">{t('nav.myApplication')}</Link></Card>
}
