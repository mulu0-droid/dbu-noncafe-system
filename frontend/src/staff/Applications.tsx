import { useState } from 'react'
import { Link } from 'react-router-dom'
import { useQuery } from '@tanstack/react-query'
import { Button, Card, StatusBadge } from '../components/ui'
import { staffApi, staffMessage } from './api'
import { fmt } from './terms'
const STATUSES = ['', 'PENDING', 'CORRECTION_REQUIRED', 'APPROVED', 'REJECTED']
export default function Applications() {
  const [status, setStatus] = useState(''); const [q, setQ] = useState(''); const [applied, setApplied] = useState(''); const [page, setPage] = useState(0)
  const query = useQuery({ queryKey: ['staff-queue', status, applied, page], queryFn: () => staffApi.queue({ status, q: applied, page }), retry: false })
  const pages = query.data ? Math.max(1, Math.ceil(query.data.total / query.data.size)) : 1
  return <Card><h1 className="font-display text-2xl font-bold text-navy">Applications</h1>
    <form className="mt-4 flex flex-wrap items-end gap-3" onSubmit={e => { e.preventDefault(); setPage(0); setApplied(q) }}>
      <label className="text-sm font-semibold">Status<select className="mt-1 block rounded-lg border border-slate-300 px-3 py-2 text-sm" value={status} onChange={e => { setStatus(e.target.value); setPage(0) }}>{STATUSES.map(s => <option key={s} value={s}>{s || 'All'}</option>)}</select></label>
      <label className="text-sm font-semibold">Search<input className="mt-1 block rounded-lg border border-slate-300 px-3 py-2 text-sm" placeholder="Reference, ID or name" value={q} onChange={e => setQ(e.target.value)} /></label>
      <Button type="submit" variant="secondary">Search</Button></form>
    {query.isLoading && <p className="mt-4 text-muted" role="status">Loading…</p>}
    {query.isError && <p role="alert" className="mt-4 text-red-600">{staffMessage(query.error)}</p>}
    {query.data && <><div className="mt-4 overflow-x-auto"><table className="w-full text-left text-sm"><thead><tr className="border-b border-slate-200 text-muted"><th className="py-2 pr-3">Reference</th><th className="pr-3">Student</th><th className="pr-3">Department</th><th className="pr-3">Status</th><th className="pr-3">Cafe access</th><th>Submitted</th></tr></thead>
      <tbody>{query.data.items.map(r => <tr key={r.id} className="border-b border-slate-100"><td className="py-2 pr-3"><Link className="font-semibold text-brand underline" to={`/staff/applications/${r.id}`}>{r.reference}</Link></td>
        <td className="pr-3">{r.studentName}<br /><span className="text-xs text-muted">{r.studentId}</span></td><td className="pr-3">{r.department}</td><td className="pr-3"><StatusBadge status={r.status} /></td><td className="pr-3">{r.cafeAccess}</td><td>{fmt(r.submittedAt)}</td></tr>)}</tbody></table></div>
      {query.data.items.length === 0 && <p className="mt-4 text-muted">No applications match.</p>}
      <div className="mt-4 flex items-center gap-3 text-sm"><Button variant="secondary" disabled={page === 0} onClick={() => setPage(p => p - 1)}>Previous</Button><span>Page {page + 1} of {pages} · {query.data.total} total</span><Button variant="secondary" disabled={page + 1 >= pages} onClick={() => setPage(p => p + 1)}>Next</Button></div></>}</Card>
}
