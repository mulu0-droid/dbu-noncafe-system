import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { Button, Card } from '../components/ui'
import { staffApi, staffMessage } from './api'
import { fmt } from './terms'
// Read-only view of the append-only audit log (the database refuses UPDATE and DELETE on it).
// ICT_ADMIN sees everything; the Cafe Manager sees business actions only.
export default function Audit() {
  const [action, setAction] = useState(''); const [actor, setActor] = useState(''); const [applied, setApplied] = useState({ action: '', actor: '' }); const [page, setPage] = useState(0)
  const q = useQuery({ queryKey: ['audit', applied, page], queryFn: () => staffApi.audit({ ...applied, page }), retry: false })
  return <Card><h1 className="font-display text-2xl font-bold text-navy">Audit log</h1>
    <form className="mt-3 flex flex-wrap items-end gap-3" onSubmit={e => { e.preventDefault(); setPage(0); setApplied({ action, actor }) }}>
      <label className="text-sm font-semibold">Action<input className="mt-1 block rounded-lg border border-slate-300 px-3 py-2 text-sm" placeholder="e.g. REGISTRATION_APPROVED" value={action} onChange={e => setAction(e.target.value)} /></label>
      <label className="text-sm font-semibold">Actor<input className="mt-1 block rounded-lg border border-slate-300 px-3 py-2 text-sm" value={actor} onChange={e => setActor(e.target.value)} /></label><Button type="submit" variant="secondary">Filter</Button></form>
    {q.isError && <p role="alert" className="mt-3 text-red-600">{staffMessage(q.error)}</p>}
    {q.data && <><div className="mt-3 overflow-x-auto"><table className="w-full text-left text-xs"><thead><tr className="border-b border-slate-200 text-muted"><th className="py-1 pr-3">When</th><th className="pr-3">Actor</th><th className="pr-3">Action</th><th className="pr-3">Outcome</th><th className="pr-3">Target</th><th>Detail</th></tr></thead>
      <tbody>{q.data.items.map(a => <tr key={a.id} className="border-b border-slate-100"><td className="py-1 pr-3">{fmt(a.at)}</td><td className="pr-3">{a.actorType}: {a.actorId}</td><td className="pr-3">{a.action}</td><td className="pr-3">{a.outcome}</td><td className="pr-3">{a.targetType ? `${a.targetType} ${a.targetId ?? ''}` : ''}</td><td className="break-words">{a.detail}</td></tr>)}</tbody></table></div>
      <div className="mt-3 flex items-center gap-3 text-sm"><Button variant="secondary" disabled={page === 0} onClick={() => setPage(p => p - 1)}>Previous</Button><span>Page {page + 1} · {q.data.total} entries</span><Button variant="secondary" disabled={(page + 1) * q.data.size >= q.data.total} onClick={() => setPage(p => p + 1)}>Next</Button></div></>}</Card>
}
