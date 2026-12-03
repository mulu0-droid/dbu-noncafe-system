import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import toast from 'react-hot-toast'
import { Button, Card, Input } from '../components/ui'
import { staffApi, staffMessage } from './api'
import { canEditSettings } from './permissions'
import { fmt, parseSections } from './terms'
import { useStaffRole } from './useStaffRole'
// Business configuration. DBU has NOT confirmed any rule: nothing is hard-coded, the policy owner (provisionally the Cafe Manager) edits it here.
// ICT_ADMIN can read but not change (the backend refuses writes with 403).
const csv = (s: string) => s.split(',').map(x => x.trim()).filter(Boolean)
function Periods({ edit }: { edit: boolean }) {
  const qc = useQueryClient(); const q = useQuery({ queryKey: ['periods'], queryFn: staffApi.periods })
  const [f, setF] = useState({ name: '', semesterLabel: '', opensAt: '', closesAt: '' })
  const create = useMutation({ mutationFn: () => staffApi.createPeriod({ ...f, opensAt: new Date(f.opensAt).toISOString(), closesAt: new Date(f.closesAt).toISOString() }),
    onSuccess: () => { toast.success('Period created'); setF({ name: '', semesterLabel: '', opensAt: '', closesAt: '' }); qc.invalidateQueries({ queryKey: ['periods'] }) }, onError: e => toast.error(staffMessage(e)) })
  const close = useMutation({ mutationFn: staffApi.closePeriod, onSuccess: () => { toast.success('Period closed'); qc.invalidateQueries({ queryKey: ['periods'] }) }, onError: e => toast.error(staffMessage(e)) })
  return <Card><h2 className="font-semibold">Registration periods</h2>
    <ul className="mt-2 space-y-1 text-sm">{(q.data ?? []).map(p => <li key={p.id} className="flex flex-wrap items-center gap-2"><span>{p.name} ({p.semesterLabel}): {fmt(p.opensAt)} to {fmt(p.closesAt)} {p.open && <strong className="text-teal">OPEN</strong>}</span>
      {edit && p.open && <button className="text-brand underline" onClick={() => close.mutate(p.id)}>Close now</button>}</li>)}{q.data?.length === 0 && <li className="text-muted">No period yet. Students see "registration closed" until one is open.</li>}</ul>
    {edit && <form className="mt-4 grid gap-3 sm:grid-cols-2" onSubmit={e => { e.preventDefault(); create.mutate() }}>
      <Input label="Name" value={f.name} onChange={e => setF({ ...f, name: e.target.value })} /><Input label="Semester label" value={f.semesterLabel} onChange={e => setF({ ...f, semesterLabel: e.target.value })} />
      <Input label="Opens" type="datetime-local" value={f.opensAt} onChange={e => setF({ ...f, opensAt: e.target.value })} /><Input label="Closes" type="datetime-local" value={f.closesAt} onChange={e => setF({ ...f, closesAt: e.target.value })} />
      <div><Button type="submit" loading={create.isPending} disabled={!f.name || !f.semesterLabel || !f.opensAt || !f.closesAt}>Add period</Button></div></form>}</Card>
}
function RulesCard({ edit }: { edit: boolean }) {
  const qc = useQueryClient(); const q = useQuery({ queryKey: ['rules'], queryFn: staffApi.rules })
  const [form, setForm] = useState<{ a: string; r: string; min: string; max: string } | null>(null)
  const cur = form ?? (q.data ? { a: q.data.allowedAcademicStatuses.join(', '), r: q.data.allowedRegistrationStatuses.join(', '), min: q.data.minAcademicYear?.toString() ?? '', max: q.data.maxAcademicYear?.toString() ?? '' } : null)
  const save = useMutation({ mutationFn: () => staffApi.saveRules({ allowedAcademicStatuses: csv(cur!.a), allowedRegistrationStatuses: csv(cur!.r), minAcademicYear: cur!.min ? Number(cur!.min) : null, maxAcademicYear: cur!.max ? Number(cur!.max) : null }),
    onSuccess: () => { toast.success('Rules saved'); setForm(null); qc.invalidateQueries({ queryKey: ['rules'] }) }, onError: e => toast.error(staffMessage(e)) })
  if (!cur) return <Card><h2 className="font-semibold">Eligibility rules</h2><p className="text-muted">Loading…</p></Card>
  return <Card><h2 className="font-semibold">Eligibility rules</h2><p className="mt-1 text-sm text-muted">UNCONFIRMED by DBU. With no academic status listed, nobody is eligible. Values must match what the Registrar returns (comma separated).</p>
    <div className="mt-3 grid gap-3 sm:grid-cols-2"><Input label="Allowed academic statuses" disabled={!edit} value={cur.a} onChange={e => setForm({ ...cur, a: e.target.value })} />
      <Input label="Required registration statuses (empty = not checked)" disabled={!edit} value={cur.r} onChange={e => setForm({ ...cur, r: e.target.value })} />
      <Input label="Minimum academic year" inputMode="numeric" disabled={!edit} value={cur.min} onChange={e => setForm({ ...cur, min: e.target.value })} /><Input label="Maximum academic year" inputMode="numeric" disabled={!edit} value={cur.max} onChange={e => setForm({ ...cur, max: e.target.value })} /></div>
    {edit && <Button className="mt-3" loading={save.isPending} onClick={() => save.mutate()}>Save rules</Button>}
    <p className="mt-2 text-xs text-muted">Version {q.data?.version}{q.data?.updatedBy ? `, last changed by ${q.data.updatedBy} on ${fmt(q.data.updatedAt)}` : ''}</p></Card>
}
function TermsCard({ edit }: { edit: boolean }) {
  const qc = useQueryClient(); const q = useQuery({ queryKey: ['terms-admin'], queryFn: staffApi.terms }); const [title, setTitle] = useState(''); const [text, setText] = useState('')
  const publish = useMutation({ mutationFn: () => staffApi.publishTerms(title, parseSections(text)), onSuccess: () => { toast.success('New terms version published'); setTitle(''); setText(''); qc.invalidateQueries({ queryKey: ['terms-admin'] }) }, onError: e => toast.error(staffMessage(e)) })
  return <Card><h2 className="font-semibold">Terms and conditions</h2><p className="mt-1 text-sm text-muted">Each publish creates a new version. Students must accept the newest version when they submit. Old versions are kept.</p>
    <ul className="mt-2 text-sm">{(q.data ?? []).map(t => <li key={t.version}>Version {t.version}: {t.title}</li>)}{q.data?.length === 0 && <li className="text-muted">No terms published yet: students cannot submit until you publish.</li>}</ul>
    {edit && <div className="mt-3 space-y-3"><Input label="Title" value={title} onChange={e => setTitle(e.target.value)} />
      <label className="block text-sm font-semibold">Text<textarea className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" rows={8} value={text} onChange={e => setText(e.target.value)} placeholder={'# 1. First section heading\nA paragraph.\nAnother paragraph.\n# 2. Next section'} /></label>
      <Button loading={publish.isPending} disabled={!title.trim() || parseSections(text).length === 0} onClick={() => publish.mutate()}>Publish new version</Button></div>}</Card>
}
function Delegations() {
  const qc = useQueryClient(); const list = useQuery({ queryKey: ['delegations'], queryFn: staffApi.delegations }); const emps = useQuery({ queryKey: ['employees'], queryFn: staffApi.employees })
  const [who, setWho] = useState(''); const [why, setWhy] = useState(''); const [until, setUntil] = useState('')
  const grant = useMutation({ mutationFn: () => staffApi.grantDelegation(who, why, new Date(until).toISOString()), onSuccess: () => { toast.success('Delegation granted'); setWhy(''); qc.invalidateQueries({ queryKey: ['delegations'] }) }, onError: e => toast.error(staffMessage(e)) })
  const revoke = useMutation({ mutationFn: staffApi.revokeDelegation, onSuccess: () => qc.invalidateQueries({ queryKey: ['delegations'] }), onError: e => toast.error(staffMessage(e)) })
  return <Card><h2 className="font-semibold">Delegated approval</h2><p className="mt-1 text-sm text-muted">Lets a Cafe Employee approve or reject for a limited time (max 30 days). Granting, revoking and every use are recorded in the audit log.</p>
    <ul className="mt-2 space-y-1 text-sm">{(list.data ?? []).map(d => <li key={d.id}>{d.delegateName}: until {fmt(d.validUntil)}, {d.revoked ? 'revoked' : d.active ? 'ACTIVE' : 'expired'} ({d.reason}) {d.active && <button className="text-brand underline" onClick={() => revoke.mutate(d.id)}>Revoke</button>}</li>)}</ul>
    <div className="mt-3 grid gap-3 sm:grid-cols-3"><label className="text-sm font-semibold">Employee<select className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" value={who} onChange={e => setWho(e.target.value)}><option value="">Choose…</option>{(emps.data ?? []).map(e => <option key={e.id} value={e.id}>{e.displayName}</option>)}</select></label>
      <Input label="Reason" value={why} onChange={e => setWhy(e.target.value)} /><Input label="Valid until" type="datetime-local" value={until} onChange={e => setUntil(e.target.value)} /></div>
    <Button className="mt-3" loading={grant.isPending} disabled={!who || why.trim().length < 5 || !until} onClick={() => grant.mutate()}>Grant delegation</Button></Card>
}
export default function Settings() {
  const role = useStaffRole(); const edit = canEditSettings(role)
  return <div className="space-y-4"><h1 className="font-display text-2xl font-bold text-navy">Settings</h1>{!edit && <p className="text-sm text-muted">Read-only for your role. Only the policy owner (Cafe Manager) can change these.</p>}
    <Periods edit={edit} /><RulesCard edit={edit} /><TermsCard edit={edit} />{edit && <Delegations />}</div>
}
