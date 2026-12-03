import { useQuery } from '@tanstack/react-query'
import { Card } from '../../components/ui'
import { registrationApi } from '../../api/services'
import { useI18n, type Key } from '../../i18n'
import type { Eligibility, EligibilityStatus } from '../../types'
// Shared by the Eligibility page and the Apply page (same query key = one cached server check). The backend re-checks at submit.
export const useEligibility = () => useQuery({ queryKey: ['eligibility'], queryFn: registrationApi.eligibility, staleTime: 30_000 })
export const effectiveStatus = (q: { isError: boolean; data?: Eligibility }): EligibilityStatus => q.isError || !q.data ? 'UNAVAILABLE' : q.data.status
export function BlockedCard({ status, reason }: { status: Exclude<EligibilityStatus, 'ELIGIBLE'>; reason?: string }) {
  const { t } = useI18n()
  return <Card><h1 className="font-display text-2xl font-bold text-navy">{t(`elig.${status}.t` as Key)}</h1><p className="mt-2 text-muted">{t(`elig.${status}.b` as Key)}</p>
    {status === 'NOT_ELIGIBLE' && reason && <p className="mt-2 text-sm">{reason}</p>}</Card>
}
