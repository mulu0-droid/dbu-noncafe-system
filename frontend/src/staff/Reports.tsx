import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import toast from 'react-hot-toast'
import { Button, Card } from '../components/ui'
import { staffApi, staffMessage } from './api'
import { fmt } from './terms'
import { useStaffRole } from './useStaffRole'
// Semester Finance reports. The Cafe Manager generates (the approved set is frozen), exports Excel/PDF (identical content) and marks it submitted.
// Finance sees SUBMITTED reports only, and only if DBU enables Finance access. The exact Finance format is unconfirmed: columns are configuration.
export default function Reports() {
  const role = useStaffRole(); const manager = role === 'CAFE_MANAGER'; const qc = useQueryClient()
  const list = useQuery({ queryKey: ['reports'], queryFn: staffApi.reports, retry: false }); const periods = useQuery({ queryKey: ['periods'], queryFn: staffApi.periods, enabled: manager })
  const [period, setPeriod] = useState(''); const [open, setOpen] = useState<string | null>(null); const [note, setNote] = useState('')
  const detail = useQuery({ queryKey: ['report', open], queryFn: () => staffApi.report(open!), enabled: !!open })
  const refresh = () => qc.invalidateQueries({ queryKey: ['reports'] })
  const gen = useMutation({ mutationFn: () => staffApi.generateReport(period), onSuccess: r => { toast.success('Report generated'); setOpen(r.id); refresh() }, onError: e => toast.error(staffMessage(e)) })
  const submit = useMutation({ mutationFn: (id: string) => staffApi.submitReport(id, note), onSuccess: () => { toast.success('Marked as submitted to Finance'); refresh(); qc.invalidateQueries({ queryKey: ['report'] }) }, onError: e => toast.error(staffMessage(e)) })
  return <div className="space-y-4"><h1 className="font-display text-2xl font-bold text-navy">Reports</h1>
    {list.isError && <p role="alert" className="text-red-600">{staffMessage(list.error)}</p>}
    {manager && <Card><h2 className="font-semibold">Generate report</h2><div className="mt-2 flex flex-wrap items-end gap-3"><label className="text-sm font-semibold">Period<select className="mt-1 block rounded-lg border border-slate-300 px-3 py-2 text-sm" value={period} onChange={e => setPeriod(e.target.value)}><option value="">Choose…</option>{(periods.data ?? []).map(p => <option key={p.id} value={p.id}>{p.name}</option>)}</select></label>
      <Button loading={gen.isPending} disabled={!period} onClick={() => gen.mutate()}>Generate from approved applications</Button></div></Card>}
    <Card><div className="overflow-x-auto"><table className="w-full text-left text-sm"><thead><tr className="border-b border-slate-200 text-muted"><th className="py-2 pr-3">Period</th><th className="pr-3">Rows</th><th className="pr-3">Status</th><th className="pr-3">Generated</th><th /></tr></thead>
      <tbody>{(list.data ?? []).map(r => <tr key={r.id} className="border-b border-slate-100"><td className="py-2 pr-3">{r.periodName}</td><td className="pr-3">{r.rowCount}</td><td className="pr-3">{r.status}{r.submittedAt ? ` (${fmt(r.submittedAt)})` : ''}</td><td className="pr-3">{fmt(r.generatedAt)} by {r.generatedBy}</td>
        <td className="space-x-3"><button className="text-brand underline" onClick={() => setOpen(r.id)}>Open</button><button className="text-brand underline" onClick={() => staffApi.downloadReport(r.id, 'excel').catch(e => toast.error(staffMessage(e)))}>Excel</button>
          <button className="text-brand underline" onClick={() => staffApi.downloadReport(r.id, 'pdf').catch(e => toast.error(staffMessage(e)))}>PDF</button></td></tr>)}</tbody></table>{list.data?.length === 0 && <p className="mt-3 text-muted">No reports yet.</p>}</div></Card>
    {detail.data && <Card><h2 className="font-semibold">Preview: {detail.data.report.periodName} ({detail.data.report.status})</h2><p className="text-xs text-muted">Phone and bank numbers are masked here; the Excel and PDF contain the full values.</p>
      <div className="mt-2 overflow-x-auto"><table className="w-full text-left text-xs"><thead><tr className="border-b border-slate-200">{detail.data.headers.map(h => <th key={h} className="py-1 pr-3">{h}</th>)}</tr></thead>
        <tbody>{detail.data.previewRows.map((r, i) => <tr key={i} className="border-b border-slate-100">{r.map((v, j) => <td key={j} className="py-1 pr-3">{v}</td>)}</tr>)}</tbody></table></div>
      {manager && detail.data.report.status === 'GENERATED' && <div className="mt-3 flex flex-wrap items-end gap-3"><label className="text-sm font-semibold">Note (optional)<input className="mt-1 block rounded-lg border border-slate-300 px-3 py-2 text-sm" value={note} onChange={e => setNote(e.target.value)} /></label>
        <Button loading={submit.isPending} onClick={() => submit.mutate(detail.data!.report.id)}>Mark as submitted to Finance</Button></div>}</Card>}</div>
}
