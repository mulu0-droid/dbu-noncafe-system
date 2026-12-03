import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import toast from 'react-hot-toast'
import { Button, Card, Input } from '../components/ui'
import { staffApi, staffMessage } from './api'
import { fmt } from './terms'
import type { StaffCreated } from './types'
const ROLES = ['CAFE_EMPLOYEE', 'CAFE_MANAGER', 'FINANCE_EMPLOYEE', 'ICT_ADMIN']
// ICT_ADMIN: technical accounts only. It can create/disable accounts but has no access to applications or documents.
export default function Accounts() {
  const qc = useQueryClient(); const q = useQuery({ queryKey: ['staff-list'], queryFn: staffApi.staff })
  const [f, setF] = useState({ username: '', email: '', displayName: '', role: 'CAFE_EMPLOYEE' }); const [shown, setShown] = useState<StaffCreated | null>(null)
  const refresh = () => qc.invalidateQueries({ queryKey: ['staff-list'] })
  const create = useMutation({ mutationFn: () => staffApi.createStaff(f), onSuccess: r => { setShown(r); setF({ ...f, username: '', email: '', displayName: '' }); refresh() }, onError: e => toast.error(staffMessage(e)) })
  const toggle = useMutation({ mutationFn: (v: { id: string; enabled: boolean }) => staffApi.updateStaff(v.id, { enabled: v.enabled }), onSuccess: refresh, onError: e => toast.error(staffMessage(e)) })
  const reset = useMutation({ mutationFn: staffApi.resetPassword, onSuccess: r => { setShown(r); refresh() }, onError: e => toast.error(staffMessage(e)) })
  const demo = useQuery({ queryKey: ['demo-cafe'], queryFn: staffApi.demoCafe, retry: false })
  const outage = useMutation({ mutationFn: staffApi.demoCafeOutage, onSuccess: () => qc.invalidateQueries({ queryKey: ['demo-cafe'] }), onError: e => toast.error(staffMessage(e)) })
  return <div className="space-y-4"><h1 className="font-display text-2xl font-bold text-navy">Staff accounts</h1>
    {shown && <Card className="border-2 border-amber-400"><h2 className="font-semibold">Temporary password for {shown.staff.username}</h2><p className="mt-2 font-mono text-lg">{shown.temporaryPassword}</p>
      <p className="mt-1 text-sm text-muted">Shown ONCE. Give it to the staff member securely; they must change it at first sign-in.</p><Button className="mt-2" variant="secondary" onClick={() => setShown(null)}>I have noted it</Button></Card>}
    <Card><div className="overflow-x-auto"><table className="w-full text-left text-sm"><thead><tr className="border-b border-slate-200 text-muted"><th className="py-2 pr-3">User</th><th className="pr-3">Role</th><th className="pr-3">Status</th><th className="pr-3">Last sign-in</th><th /></tr></thead>
      <tbody>{(q.data ?? []).map(s => <tr key={s.id} className="border-b border-slate-100"><td className="py-2 pr-3">{s.displayName}<br /><span className="text-xs text-muted">{s.username} · {s.email}</span></td><td className="pr-3">{s.role}</td><td className="pr-3">{s.enabled ? (s.locked ? 'Locked' : 'Active') : 'Disabled'}</td><td className="pr-3">{fmt(s.lastLoginAt)}</td>
        <td className="space-x-3"><button className="text-brand underline" onClick={() => toggle.mutate({ id: s.id, enabled: !s.enabled })}>{s.enabled ? 'Disable' : 'Enable'}</button><button className="text-brand underline" onClick={() => reset.mutate(s.id)}>Reset password</button></td></tr>)}</tbody></table></div></Card>
    <Card><h2 className="font-semibold">Create account</h2><form className="mt-3 grid gap-3 sm:grid-cols-2" onSubmit={e => { e.preventDefault(); create.mutate() }}>
      <Input label="Username (3-28: a-z 0-9 . _ -)" value={f.username} onChange={e => setF({ ...f, username: e.target.value.toLowerCase() })} /><Input label="Display name" value={f.displayName} onChange={e => setF({ ...f, displayName: e.target.value })} />
      <Input label="Email (receives sign-in codes)" type="email" value={f.email} onChange={e => setF({ ...f, email: e.target.value })} />
      <label className="text-sm font-semibold">Role<select className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" value={f.role} onChange={e => setF({ ...f, role: e.target.value })}>{ROLES.map(r => <option key={r}>{r}</option>)}</select></label>
      <div><Button type="submit" loading={create.isPending} disabled={!f.username || !f.email || !f.displayName}>Create</Button></div></form></Card>
    {demo.data && <Card><h2 className="font-semibold">Demo tools (demo profile only)</h2><p className="mt-1 text-sm text-muted">Mock Cafe system: {demo.data.failing ? 'IN OUTAGE' : 'working'}; calls {demo.data.totalCalls}, distinct grants {demo.data.distinctBlocks} (retries never raise the grant count).</p>
      <Button className="mt-2" variant="secondary" onClick={() => outage.mutate(!demo.data.failing)}>{demo.data.failing ? 'End simulated outage' : 'Simulate Cafe outage'}</Button></Card>}</div>
}
