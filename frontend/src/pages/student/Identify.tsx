import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { useMutation } from '@tanstack/react-query'
import { Navigate, useNavigate } from 'react-router-dom'
import { Button, Card, Input, Logo } from '../../components/ui'
import { authApi, USE_MOCK } from '../../api/services'
import { useErrMsg } from '../../api/useErrMsg'
import { pending } from '../../auth/pending'
import { useAuth } from '../../auth/useAuth'
import { LanguageSwitcher, useI18n, type Key } from '../../i18n'
const schema = z.object({ universityId: z.string().trim().min(1, 'val.id.required').max(30, 'val.id.long').regex(/^[A-Za-z0-9/]+$/, 'val.id.chars') })
type F = z.infer<typeof schema>
export default function Identify() {
  const nav = useNavigate(); const { t } = useI18n(); const errMsg = useErrMsg(); const { user, loading, expired, clearExpired } = useAuth() // `expired` is set by the global 401 handler
  const { register, handleSubmit, formState: { errors } } = useForm<F>({ resolver: zodResolver(schema) })
  // The same screen follows for every well-formed ID, so the UI never confirms or denies that an ID exists.
  const m = useMutation({ mutationFn: (v: F) => authApi.start(v.universityId), onSuccess: (r, v) => { clearExpired(); pending.set({ universityId: v.universityId, ...r }); nav('/verify') } })
  if (loading) return <p className="p-10 text-muted" role="status">{t('common.loading')}</p>
  if (user) return <Navigate to="/eligibility" replace /> // already signed in: never ask for the ID again
  const ee = errors.universityId?.message
  return <div className="grid min-h-screen place-items-center px-4"><LanguageSwitcher className="fixed right-3 top-3" /><div className="w-full max-w-md"><div className="mb-6 flex justify-center"><Logo /></div>
    <Card><h1 className="font-display text-2xl font-bold text-navy">{t('identify.title')}</h1>
      {expired && <p role="alert" className="mt-3 rounded-lg bg-amber-50 p-3 text-sm text-amber-800">{t('err.401')}</p>}
      <p className="mt-1 text-sm text-muted">{t('identify.intro')}</p>
      <form className="mt-6 space-y-4" onSubmit={handleSubmit(v => { if (!m.isPending) m.mutate(v) })} noValidate>
        <Input label={t('identify.idLabel')} autoComplete="off" error={ee ? t(ee as Key) : undefined} {...register('universityId')} />
        {m.isError && <p role="alert" className="rounded-lg bg-red-50 p-3 text-sm text-red-700">{errMsg(m.error)}</p>}
        <Button type="submit" loading={m.isPending} className="w-full">{t('identify.continue')}</Button></form>
      {USE_MOCK && <p className="mt-4 text-xs text-muted">Mock mode (dev only): ID DBU1400001 with code 123456. Any other ID looks identical until the code step.</p>}</Card></div></div>
}
