import { Card } from '../components/ui'
import { useI18n, type Key } from '../i18n'
// Honest placeholder: these routes exist in the nav but are NOT implemented (they need backend endpoints that aren't in the agreed list yet).
export default function Soon({ titleKey }: { titleKey: Key }) {
  const { t } = useI18n()
  return <Card><h1 className="font-display text-2xl font-bold text-navy">{t(titleKey)}</h1><p className="mt-2 text-muted">{t('soon.body')}</p></Card>
}
