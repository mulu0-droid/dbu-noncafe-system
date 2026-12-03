import { useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import toast from 'react-hot-toast'
import { Button, Card, StatusBadge } from '../components/ui'
import { staffApi, staffMessage } from './api'
import { fmt } from './terms'
import type { Detail } from './types'
// Buttons are shown from `capabilities` returned by the backend, which re-checks the role on every action.
export default function ApplicationDetail() {
  const { id = '' } = useParams(); const qc = useQueryClient()
  const q = useQuery({ queryKey: ['staff-detail', id], queryFn: () => staffApi.detail(id), retry: false })
  const [reason, setReason] = useState(''); const [bank, setBank] = useState('VERIFIED')
  const done = (d: Detail) => { qc.setQueryData(['staff-detail', id], d); qc.invalidateQueries({ queryKey: ['staff-queue'] }); setReason('') }
  const fail = (e: any) => toast.error(staffMessage(e))
  const correction = useMutation({ mutationFn: () => staffApi.requestCorrection(id, reason), onSuccess: d => { done(d); toast.success('Correction requested') }, onError: fail })
  const approve = useMutation({ mutationFn: () => staffApi.decide(id, 'APPROVE', reason || undefined), onSuccess: d => { done(d); toast.success('Approved') }, onError: fail })
  const reject = useMutation({ mutationFn: () => staffApi.decide(id, 'REJECT', reason), onSuccess: d => { done(d); toast.success('Rejected') }, onError: fail })
  const retry = useMutation({ mutationFn: () => staffApi.retrySync(id), onSuccess: d => { done(d); toast.success('Cafe update queued again') }, onError: fail })
  const setBankV = useMutation({ mutationFn: () => staffApi.setBank(id, bank), onSuccess: d => { done(d); toast.success('Saved') }, onError: fail })
  if (q.isLoading) return <p className="text-muted" role="status">Loading…</p>
  if (q.isError || !q.data) return <Card><p role="alert" className="text-red-600">{staffMessage(q.error)}</p><Link className="text-brand underline" to="/staff/applications">Back to the list</Link></Card>
  const d = q.data; const c = d.capabilities; const busy = correction.isPending || approve.isPending || reject.isPending
  const row = (l: string, v: string | number | null | undefined) => <div><dt className="text-sm font-semibold">{l}</dt><dd className="break-words text-sm text-muted">{v ?? '-'}</dd></div>
  return <div className="space-y-4"><Link className="text-sm text-brand underline" to="/staff/applications">← Applications</Link>
    <Card><div className="flex flex-wrap items-center justify-between gap-3"><h1 className="font-display text-2xl font-bold text-navy">{d.reference}</h1><StatusBadge status={d.status} /></div>
      <dl className="mt-4 grid gap-3 sm:grid-cols-3">{row('Student', d.studentName)}{row('University ID', d.studentId)}{row('Department', d.department)}{row('Faculty', d.faculty)}{row('Academic year', d.academicYear)}
        {row('Submitted', fmt(d.submittedAt))}{row('Mobile network', d.network)}{row('Phone', d.phone)}{row('Bank account', d.bankAccount)}{row('Bank verification', d.bankVerification)}{row('Terms version', d.termsVersion)}{row('Terms accepted', fmt(d.termsAcceptedAt))}
        {row('Cafe access', d.cafeAccess)}{d.decidedBy && row('Decided by', `${d.decidedBy}${d.decidedUnderDelegation ? ' (under delegation)' : ''}`)}{d.decidedAt && row('Decided at', fmt(d.decidedAt))}
        {d.correctionReason && row('Correction requested', d.correctionReason)}{d.decisionReason && row('Decision reason', d.decisionReason)}</dl></Card>
    {d.sync && <Card><h2 className="font-semibold">Cafe system update</h2><p className="mt-1 text-sm text-muted">Status {d.sync.status}, attempts {d.sync.attempts}{d.sync.lastError ? `, last error: ${d.sync.lastError}` : ''}. Retries re-use the same request key, so no duplicate is created.</p>
      {c.canRetrySync && <Button className="mt-3" variant="secondary" loading={retry.isPending} onClick={() => retry.mutate()}>Retry Cafe update</Button>}</Card>}
    {c.canViewDocuments && <Card><h2 className="font-semibold">Documents</h2><ul className="mt-2 space-y-1 text-sm">{d.documents.map(x => <li key={x.id} className="flex flex-wrap items-center gap-2"><span className="break-words">{x.name} ({x.type}, {Math.max(1, Math.round(x.sizeBytes / 1024))} KB)</span>
      <button className="text-brand underline" onClick={() => staffApi.downloadDocument(d.id, x.id, x.name).catch(fail)}>Download</button></li>)}</ul><p className="mt-2 text-xs text-muted">Every download is recorded in the audit log.</p></Card>}
    {(c.canRequestCorrection || c.canDecide) && <Card><h2 className="font-semibold">Review</h2>
      <label className="mt-3 block text-sm font-semibold">Reason / note<textarea className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" rows={3} value={reason} onChange={e => setReason(e.target.value)} placeholder="Required for corrections and rejections (at least 5 characters)" /></label>
      <div className="mt-3 flex flex-wrap gap-2">{c.canRequestCorrection && <Button variant="secondary" disabled={reason.trim().length < 5 || busy} loading={correction.isPending} onClick={() => correction.mutate()}>Request correction</Button>}
        {c.canDecide && <><Button disabled={busy} loading={approve.isPending} onClick={() => approve.mutate()}>Approve</Button><Button variant="secondary" disabled={reason.trim().length < 5 || busy} loading={reject.isPending} onClick={() => reject.mutate()}>Reject</Button></>}</div>
      {!c.canDecide && c.canRequestCorrection && <p className="mt-2 text-xs text-muted">Only a Cafe Manager (or an employee with an active delegation) can approve or reject.</p>}</Card>}
    {c.canSetBank && <Card><h2 className="font-semibold">Bank verification</h2><div className="mt-2 flex flex-wrap items-center gap-2"><select className="rounded-lg border border-slate-300 px-3 py-2 text-sm" value={bank} onChange={e => setBank(e.target.value)}>
      {['VERIFIED', 'NAME_MISMATCH', 'FINANCE_REVIEW'].map(o => <option key={o}>{o}</option>)}</select><Button variant="secondary" loading={setBankV.isPending} onClick={() => setBankV.mutate()}>Save</Button></div></Card>}
    <Card><h2 className="font-semibold">History</h2><ol className="mt-2 space-y-1 text-sm text-muted">{d.history.map((h, i) => <li key={i}>{fmt(h.at)}: {h.from ? `${h.from} → ` : ''}{h.to} by {h.actorType === 'STUDENT' ? 'student' : h.actorId}{h.reason ? ` (${h.reason})` : ''}</li>)}</ol></Card></div>
}
