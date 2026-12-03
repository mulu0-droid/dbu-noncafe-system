import { useRef, useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { NETWORKS, CBE_PLACEHOLDER, cbeAccountError, phoneError, type MobileNetwork } from '../../validation'
import { Check, Lock } from 'lucide-react'
import toast from 'react-hot-toast'
import { Button, Card, Input } from '../../components/ui'
import FileInput from '../../components/FileInput'
import TermsDialog from '../../components/TermsDialog'
import { registrationApi } from '../../api/services'
import { useErrMsg } from '../../api/useErrMsg'
import { useI18n, type Key } from '../../i18n'
import { BlockedCard, effectiveStatus, useEligibility } from './eligibilityShared'
import { useAuth } from '../../auth/useAuth'
import type { Student, SubmitResult } from '../../types'
// One object-level check so EVERY field reports its error even before a network is chosen (a failing enum would otherwise skip the whole superRefine).
const schema = z.object({ network: z.string().nullish(), phone: z.string(), bankAccountNumber: z.string() })
  .superRefine((v, c) => {
    const net = v.network === 'ETHIO_TELECOM' || v.network === 'SAFARICOM' ? v.network : ''
    if (!net) c.addIssue({ code: 'custom', path: ['network'], message: 'val.network.required' })
    const pe = phoneError(v.phone, net); if (pe) c.addIssue({ code: 'custom', path: ['phone'], message: pe })
    const be = cbeAccountError(v.bankAccountNumber); if (be) c.addIssue({ code: 'custom', path: ['bankAccountNumber'], message: be }) })
type F = { network: MobileNetwork; phone: string; bankAccountNumber: string }
const masked = (n: string) => `•••• ${n.slice(-4)}`
export default function Apply() {
  const { t, lang } = useI18n(); const errMsg = useErrMsg(); const s = useAuth().user as Student; const nav = useNavigate(); const correcting = useSearchParams()[0].get('correct') === '1' // answering a staff correction request
  const elig = useEligibility(); const qc = useQueryClient()
  const terms = useQuery({ queryKey: ['terms'], queryFn: registrationApi.terms, staleTime: 0 })
  const [step, setStep] = useState<'form' | 'review'>('form'); const [data, setData] = useState<F | null>(null)
  const [files, setFiles] = useState<File[]>([]); const [noFiles, setNoFiles] = useState(false); const [progress, setProgress] = useState(0)
  const [reading, setReading] = useState(false); const [acceptedVersion, setAcceptedVersion] = useState<string | null>(null); const [acceptedAt, setAcceptedAt] = useState<Date | null>(null)
  const [result, setResult] = useState<SubmitResult | null>(null)
  const key = useRef(crypto.randomUUID()); const sent = useRef(false) // one idempotency key per form; `sent` blocks double-clicks
  const { register, handleSubmit, trigger, watch, formState: { errors, isValid } } = useForm<F>({ resolver: zodResolver(schema) as any, mode: 'onChange' })
  const network = watch('network') as MobileNetwork | undefined
  const accepted = !!terms.data && acceptedVersion === terms.data.version // a newer published version voids acceptance
  const submit = useMutation({
    // Official name, ID, and department are deliberately NOT sent: the backend reads them from the Registrar.
    mutationFn: (v: F) => { const f = new FormData(); f.append('network', v.network); f.append('phone', v.phone); f.append('bankAccountNumber', v.bankAccountNumber); f.append('termsVersion', acceptedVersion!); files.forEach(x => f.append('documents', x)); return correcting ? registrationApi.resubmit(f, setProgress) : registrationApi.submit(f, key.current, setProgress) },
    onSuccess: r => { setResult(r); qc.invalidateQueries({ queryKey: ['eligibility'] }); qc.invalidateQueries({ queryKey: ['my-registration'] }) }, // a cached ELIGIBLE must not survive a successful submit
    onError: e => { sent.current = false; toast.error(errMsg(e)); terms.refetch() } })
  const onReview = (v: F) => { if (!files.length && !correcting) return setNoFiles(true); setNoFiles(false); setData(v); setStep('review') }
  const doSubmit = () => { if (sent.current || submit.isPending || !accepted || !data) return; sent.current = true; submit.mutate(data) }
  const em = (m?: string) => m ? t(m as Key) : undefined // zod messages are i18n keys
  if (result) return <Card className="mx-auto max-w-xl"><h1 className="font-display text-2xl font-bold text-navy">{t('done.title')}</h1>
    <p className="mt-2">{t('done.ref')} <strong>{result.reference}</strong></p><p className="mt-2 text-muted">{t(`bank.${result.bankVerification}` as Key)}</p>
    <Button className="mt-5" onClick={() => nav('/dashboard')}>{t('done.back')}</Button></Card>
  if (elig.isLoading && !correcting) return <p className="text-muted" role="status">{t('elig.checking')}</p>
  const st = effectiveStatus(elig)
  if (st !== 'ELIGIBLE' && !correcting) return <BlockedCard status={st} reason={elig.data?.reason} />
  const ro = (l: string, v: string | number) => <div><span className="mb-1.5 block text-sm font-semibold">{l}</span><div className="flex items-center justify-between gap-2 rounded-lg bg-slate-100 px-3.5 py-2.5 text-sm"><span className="min-w-0 break-words">{v}</span><Lock className="h-3.5 w-3.5 flex-none text-muted" aria-label={t('field.readonly')} /></div></div>
  const official = <div className="grid gap-4 sm:grid-cols-2">{ro(t('field.name'), s.name)}{ro(t('field.id'), s.universityId)}{ro(t('field.dept'), s.department)}{s.year != null && ro(t('field.year'), s.year)}</div>
  const netLabel = (k: MobileNetwork) => t(`network.${k}` as Key)
  return <Card className="mx-auto max-w-2xl"><h1 className="font-display text-2xl font-bold text-navy">{t('apply.title')}</h1>
    {step === 'form' ? <>
      <p className="mt-1 text-sm text-muted">{t('apply.officialNote')}</p>
      <form className="mt-6 space-y-5" onSubmit={handleSubmit(onReview)} noValidate>{official}
        <fieldset><legend className="mb-1.5 block text-sm font-semibold">{t('apply.network')}</legend>
          <div className="flex flex-wrap gap-4">{(Object.keys(NETWORKS) as MobileNetwork[]).map(k => <label key={k} className="flex items-center gap-2 text-sm">
            <input type="radio" value={k} {...register('network', { onChange: () => trigger('phone') })} />{t('apply.networkOption', { label: netLabel(k), prefix: NETWORKS[k].prefix })}</label>)}</div>
          {errors.network && <p role="alert" className="mt-1.5 text-sm text-red-600">{em(errors.network.message)}</p>}</fieldset>
        <Input label={network ? t('apply.phoneStarts', { prefix: NETWORKS[network].prefix }) : t('apply.phone')} inputMode="numeric" autoComplete="tel-national"
          placeholder={network ? NETWORKS[network].placeholder : '09XXXXXXXX / 07XXXXXXXX'} error={em(errors.phone?.message)}
          hint={network ? t('apply.phoneHintNet', { label: netLabel(network), prefix: NETWORKS[network].prefix }) : t('apply.phoneHintNone')} {...register('phone')} />
        <Input label={t('apply.cbe')} inputMode="numeric" autoComplete="off" placeholder={CBE_PLACEHOLDER} error={em(errors.bankAccountNumber?.message)} hint={t('apply.cbeHint')} {...register('bankAccountNumber')} />
        <FileInput files={files} onChange={f => { setFiles(f); setNoFiles(false) }} progress={progress} />
        {noFiles && <p role="alert" className="text-sm text-red-600">{t('apply.docsRequired')}</p>}
        <Button type="submit" disabled={!isValid}>{t('apply.review')}</Button></form></>
    : <div className="mt-4 space-y-5"><p className="text-sm text-muted">{t('review.intro')}</p>{official}
      <dl className="grid gap-3 text-sm sm:grid-cols-2"><div><dt className="font-semibold">{t('review.phone')}</dt><dd>{data!.phone} ({netLabel(data!.network)})</dd></div><div><dt className="font-semibold">{t('review.cbe')}</dt><dd>{masked(data!.bankAccountNumber)}</dd></div>
        <div className="sm:col-span-2"><dt className="font-semibold">{t('review.docs')}</dt><dd className="break-words">{files.map(f => f.name).join(', ')}</dd></div></dl>
      <div className="rounded-xl border border-slate-200 p-4"><h2 className="font-semibold">{t('terms.heading')}</h2>
        {terms.isError ? <p role="alert" className="mt-2 text-sm text-red-600">{t('terms.loadFail')} <button className="underline" onClick={() => terms.refetch()}>{t('terms.retry')}</button></p>
          : <div className="mt-2 flex flex-wrap items-center gap-3"><Button variant="secondary" disabled={!terms.data} onClick={() => setReading(true)}>{t('terms.read')}</Button>
            {accepted ? <span className="flex items-center gap-1.5 text-sm font-semibold text-teal" role="status"><Check className="h-4 w-4 flex-none" />{t('terms.acceptedAt', { v: acceptedVersion!, time: acceptedAt?.toLocaleTimeString(lang) ?? '' })}</span> : <span className="text-sm text-muted">{t('terms.notAccepted')}</span>}</div>}</div>
      <div className="flex flex-wrap gap-2"><Button variant="secondary" disabled={submit.isPending} onClick={() => setStep('form')}>{t('review.back')}</Button>
        <Button disabled={!accepted} loading={submit.isPending} onClick={doSubmit}>{t('review.submit')}</Button></div>
      {!accepted && <p className="text-sm text-muted">{t('review.needAccept')}</p>}</div>}
    {reading && terms.data && <TermsDialog terms={terms.data} onClose={() => setReading(false)} onAccept={() => { setAcceptedVersion(terms.data!.version); setAcceptedAt(new Date()); setReading(false) }} />}
  </Card>
}
