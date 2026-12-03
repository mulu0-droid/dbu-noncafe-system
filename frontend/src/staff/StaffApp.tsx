import { useState } from 'react'
import { api } from '../api/client'
import { Navigate, NavLink, Outlet, Route, Routes, useLocation, useNavigate } from 'react-router-dom'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Button, Card, Input } from '../components/ui'
import { staffApi, staffMessage } from './api'
import { canAccess, homeFor, type Area } from './permissions'
import type { StaffMe } from './types'
import Applications from './Applications'
import ApplicationDetail from './ApplicationDetail'
import Settings from './Settings'
import Accounts from './Accounts'
import Reports from './Reports'
import Audit from './Audit'

// Staff portal (English only). Separate session/role handling from the student portal; every permission is ALSO enforced by the backend.
const useStaff = () => { const q = useQuery({ queryKey: ['staff-me'], queryFn: staffApi.me, retry: false, staleTime: 60_000 }); return { staff: q.data, loading: q.isLoading } }

const NAV: [Area, string, string][] = [['applications', '/staff/applications', 'Applications'], ['reports', '/staff/reports', 'Reports'], ['settings', '/staff/settings', 'Settings'],
  ['accounts', '/staff/accounts', 'Accounts'], ['audit', '/staff/audit', 'Audit log']]

function Layout({ staff }: { staff: StaffMe }) {
  const qc = useQueryClient(); const nav = useNavigate()
  const out = async () => { try { await staffApi.logout() } catch { /* clear locally anyway */ } qc.clear(); nav('/staff/login', { replace: true }) }
  const cls = ({ isActive }: { isActive: boolean }) => `rounded-lg px-3 py-1.5 text-sm font-semibold ${isActive ? 'bg-brand text-white' : 'text-navy hover:bg-slate-100'}`
  return <div className="min-h-screen bg-slate-50"><header className="border-b border-slate-200 bg-white"><div className="mx-auto flex max-w-6xl flex-wrap items-center gap-3 px-4 py-3">
    <span className="font-display text-lg font-bold text-navy">Non-Cafe staff portal</span>
    <nav className="flex flex-wrap gap-1" aria-label="Staff">{NAV.filter(([a]) => canAccess(staff.role, a)).map(([a, to, label]) => <NavLink key={a} to={to} className={cls}>{label}</NavLink>)}</nav>
    <span className="ml-auto text-sm text-muted">{staff.displayName} · {staff.role.replace('_', ' ')}</span><Button variant="secondary" onClick={out}>Sign out</Button></div></header>
    <main className="mx-auto max-w-6xl px-4 py-6"><Outlet context={staff} /></main></div>
}

function Gate({ area }: { area?: Area }) {
  const { staff, loading } = useStaff(); const loc = useLocation()
  if (loading) return <p className="p-6 text-muted" role="status">Loading…</p>
  if (!staff) return <Navigate to="/staff/login" replace />
  if (staff.mustChangePassword && loc.pathname !== '/staff/password') return <Navigate to="/staff/password" replace />
  if (area && !canAccess(staff.role, area)) return <Navigate to={homeFor(staff.role)} replace />
  return <Layout staff={staff} />
}

function Home() { const { staff } = useStaff(); return <Navigate to={staff ? homeFor(staff.role) : '/staff/login'} replace /> }

function StaffLogin() {
  const qc = useQueryClient(); const nav = useNavigate()
  const [step, setStep] = useState<'password' | 'code'>('password'); const [username, setUsername] = useState(''); const [password, setPassword] = useState(''); const [code, setCode] = useState('')
  const [busy, setBusy] = useState(false); const [error, setError] = useState('')
  const login = async () => { setBusy(true); setError(''); try { await api.get('/auth/csrf'); await staffApi.login(username.trim(), password); setStep('code'); setPassword('') } catch (e: any) { setError(staffMessage(e)) } finally { setBusy(false) } }
  const verify = async () => { setBusy(true); setError(''); try { const me = await staffApi.verify(username.trim(), code.trim()); qc.setQueryData(['staff-me'], me); nav(me.mustChangePassword ? '/staff/password' : homeFor(me.role), { replace: true }) } catch (e: any) { setError(staffMessage(e)) } finally { setBusy(false) } }
  return <div className="grid min-h-screen place-items-center bg-slate-50 p-4"><Card className="w-full max-w-md"><h1 className="font-display text-2xl font-bold text-navy">Staff sign-in</h1>
    {step === 'password' ? <form className="mt-4 space-y-4" onSubmit={e => { e.preventDefault(); void login() }}>
      <Input label="Username" autoComplete="username" value={username} onChange={e => setUsername(e.target.value)} />
      <Input label="Password" type="password" autoComplete="current-password" value={password} onChange={e => setPassword(e.target.value)} />
      {error && <p role="alert" className="text-sm text-red-600">{error}</p>}<Button type="submit" loading={busy} disabled={!username || !password}>Continue</Button></form>
    : <form className="mt-4 space-y-4" onSubmit={e => { e.preventDefault(); void verify() }}><p className="text-sm text-muted">A one-time code was sent to your staff email. Enter it below.</p>
      <Input label="Code" inputMode="numeric" autoComplete="one-time-code" value={code} onChange={e => setCode(e.target.value.replace(/\D/g, ''))} />
      {error && <p role="alert" className="text-sm text-red-600">{error}</p>}
      <div className="flex gap-2"><Button type="submit" loading={busy} disabled={code.length < 4}>Sign in</Button><Button type="button" variant="secondary" onClick={() => { setStep('password'); setCode(''); setError('') }}>Back</Button></div></form>}</Card></div>
}

function ChangePassword() {
  const qc = useQueryClient(); const nav = useNavigate(); const { staff } = useStaff()
  const [cur, setCur] = useState(''); const [next, setNext] = useState(''); const [again, setAgain] = useState(''); const [busy, setBusy] = useState(false); const [error, setError] = useState('')
  const go = async () => { if (next !== again) return setError('The new passwords do not match.')
    setBusy(true); setError(''); try { await staffApi.changePassword(cur, next); const me = await staffApi.me(); qc.setQueryData(['staff-me'], me); nav(homeFor(me.role), { replace: true }) } catch (e: any) { setError(staffMessage(e)) } finally { setBusy(false) } }
  return <Card className="mx-auto max-w-md"><h1 className="font-display text-2xl font-bold text-navy">Change password</h1>
    {staff?.mustChangePassword && <p className="mt-2 text-sm text-amber-700">You are using a temporary password. Choose a new one to continue.</p>}
    <form className="mt-4 space-y-4" onSubmit={e => { e.preventDefault(); void go() }}>
      <Input label="Current password" type="password" autoComplete="current-password" value={cur} onChange={e => setCur(e.target.value)} />
      <Input label="New password" type="password" autoComplete="new-password" hint="12-64 characters, with letters and digits." value={next} onChange={e => setNext(e.target.value)} />
      <Input label="Repeat new password" type="password" autoComplete="new-password" value={again} onChange={e => setAgain(e.target.value)} />
      {error && <p role="alert" className="text-sm text-red-600">{error}</p>}<Button type="submit" loading={busy} disabled={!cur || !next}>Save password</Button></form></Card>
}

export default function StaffApp() {
  return <Routes><Route path="login" element={<StaffLogin />} />
    <Route element={<Gate />}><Route index element={<Home />} /><Route path="password" element={<ChangePassword />} /></Route>
    <Route element={<Gate area="applications" />}><Route path="applications" element={<Applications />} /><Route path="applications/:id" element={<ApplicationDetail />} /></Route>
    <Route element={<Gate area="settings" />}><Route path="settings" element={<Settings />} /></Route>
    <Route element={<Gate area="accounts" />}><Route path="accounts" element={<Accounts />} /></Route>
    <Route element={<Gate area="reports" />}><Route path="reports" element={<Reports />} /></Route>
    <Route element={<Gate area="audit" />}><Route path="audit" element={<Audit />} /></Route>
    <Route path="*" element={<Navigate to="/staff" replace />} /></Routes>
}
