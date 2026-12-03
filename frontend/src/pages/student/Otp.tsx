import { useEffect, useRef, useState } from 'react'
import { Navigate, useNavigate } from 'react-router-dom'
import { useMutation } from '@tanstack/react-query'
import toast from 'react-hot-toast'
import { Button, Card } from '../../components/ui'
import { authApi, studentApi } from '../../api/services'
import { useErrMsg } from '../../api/useErrMsg'
import { retryAfter, SessionNotEstablished, timeKey } from '../../api/errors'
import { pending } from '../../auth/pending'
import { useAuth } from '../../auth/useAuth'
import { LanguageSwitcher, useI18n } from '../../i18n'
function useCountdown(start: number) {
  const [n, setN] = useState(start)
  useEffect(() => { if (n <= 0) return; const t = setTimeout(() => setN(n - 1), 1000); return () => clearTimeout(t) }, [n])
  return [n, setN] as const
}
const fmt = (s: number) => `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`
export default function Otp() {
  const { t } = useI18n(); const errMsg = useErrMsg(); const nav = useNavigate(); const { user, setUser } = useAuth()
  // Snapshot taken once at mount. Clearing the in-memory store later (after success) can therefore never change what this page renders.
  // (Root cause of the "verified, then back to the ID page" bug: the old code cleared the store BEFORE the route change committed,
  // and rendered <Navigate to="/identify"> whenever the store was empty.)
  const p = useRef(pending.get()).current
  const [code, setCode] = useState('') // the only place a code lives: this component’s state, cleared after every attempt
  const [expiry, setExpiry] = useCountdown(p?.expiresInSeconds ?? 0)
  const [cooldown, setCooldown] = useCountdown(p?.resendAfterSeconds ?? 0)
  const [lock, setLock] = useCountdown(0) // backend throttling (429)
  const verify = useMutation({
    mutationFn: async (c: string) => {
      const v = await authApi.verifyOtp(p!.universityId, c)
      // A 200 from verify-otp is NOT proof that a session exists. Ask the server (cookie) before treating the student as signed in.
      try { return { ...v, ...(await studentApi.me()) } } catch { throw new SessionNotEstablished() } },
    onSuccess: u => { setUser(u); pending.clear(); toast.success(t('otp.verified')); nav('/eligibility', { replace: true }) },
    onError: e => { if ((e as any)?.response?.status === 429) setLock(retryAfter(e) || 60) }, onSettled: () => setCode('') })
  const resend = useMutation({ mutationFn: () => authApi.resendOtp(p!.universityId),
    onSuccess: r => { setExpiry(r.expiresInSeconds); setCooldown(r.resendAfterSeconds); setCode(''); verify.reset(); toast.success(t('otp.resent')) },
    onError: e => { toast.error(errMsg(e)); if ((e as any)?.response?.status === 429) setCooldown(retryAfter(e) || 60) } })
  if (user) return <Navigate to="/eligibility" replace /> // whatever the ordering of state updates, a signed-in student ends on eligibility
  if (!p) return <Navigate to="/identify" replace />
  const blocked = lock > 0; const canVerify = code.length === 6 && expiry > 0 && !blocked && !verify.isPending
  const lt = timeKey(lock)
  return <div className="grid min-h-screen place-items-center px-4"><LanguageSwitcher className="fixed right-3 top-3" /><Card className="w-full max-w-md">
    <form onSubmit={e => { e.preventDefault(); if (canVerify) verify.mutate(code) }} noValidate>
    <h1 className="font-display text-2xl font-bold text-navy">{t('otp.title')}</h1>
    <p className="mt-1 text-sm text-muted">{t('otp.intro')}{p.maskedEmail ? <> ({p.maskedEmail})</> : null}.</p>
    <label htmlFor="otp" className="mt-6 block text-sm font-semibold">{t('otp.label')}</label>
    <input id="otp" inputMode="numeric" autoComplete="one-time-code" value={code} disabled={blocked} onChange={e => setCode(e.target.value.replace(/\D/g, '').slice(0, 6))}
      className="mt-1.5 w-full rounded-lg border border-slate-300 px-4 py-3 text-center text-2xl tracking-[0.5em]" />
    {verify.isError && <p role="alert" className="mt-3 text-sm text-red-600">{errMsg(verify.error)}{blocked ? ` ${t('otp.retryIn', { time: t(lt.key, lt.params) })}` : ''}</p>}
    <p className="mt-3 text-sm text-muted" aria-live="polite">{expiry > 0 ? t('otp.expiresIn', { time: fmt(expiry) }) : t('otp.expired')}</p>
    <p className="mt-2 text-xs text-muted">{t('otp.help')}</p>
    <Button type="submit" className="mt-4 w-full" disabled={!canVerify} loading={verify.isPending}>{t('otp.verify')}</Button>
    <Button type="button" variant="ghost" className="mt-2 w-full" disabled={cooldown > 0} loading={resend.isPending} onClick={() => resend.mutate()}>{cooldown > 0 ? t('otp.resendIn', { s: cooldown }) : t('otp.resend')}</Button>
    <Button type="button" variant="ghost" className="mt-1 w-full" onClick={() => { pending.clear(); nav('/identify', { replace: true }) }}>{t('otp.changeId')}</Button></form></Card></div>
}
