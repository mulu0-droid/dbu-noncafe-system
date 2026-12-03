import { Link } from 'react-router-dom'
import { Logo, Card } from '../components/ui'
import { LanguageSwitcher, useI18n, type Key } from '../i18n'
const steps: Key[] = ['landing.s1', 'landing.s2', 'landing.s3', 'landing.s4', 'landing.s5', 'landing.s6']
export default function Landing() {
  const { t } = useI18n()
  return <div className="min-h-screen"><header className="bg-navy"><div className="mx-auto flex max-w-6xl items-center justify-between gap-3 px-4 py-4"><Logo light /><LanguageSwitcher className="flex-none" /></div>
    <div className="mx-auto max-w-6xl px-4 pb-20 pt-14"><h1 className="max-w-2xl font-display text-4xl font-bold leading-tight text-white md:text-5xl">{t('landing.title')}</h1>
      <p className="mt-4 max-w-xl text-lg text-white/80">{t('landing.sub')}</p>
      <Link to="/identify" className="mt-8 inline-block rounded-lg bg-teal px-6 py-3 font-semibold text-white hover:bg-teal/90">{t('landing.start')}</Link>
      <p className="mt-3 text-sm text-white/60">{t('landing.period')}</p></div></header>
    <main className="mx-auto max-w-6xl px-4 py-12"><h2 className="font-display text-2xl font-bold text-navy">{t('landing.how')}</h2>
      <ol className="mt-6 grid gap-4 md:grid-cols-3">{steps.map((s, i) => <li key={s}><Card className="h-full"><span className="text-sm font-semibold text-teal">{t('landing.step', { n: i + 1 })}</span><p className="mt-1 font-semibold">{t(s)}</p></Card></li>)}</ol>
      <Card className="mt-10"><h2 className="font-display text-xl font-bold text-navy">{t('landing.helpTitle')}</h2><p className="mt-2 text-muted">{t('landing.helpBody')}</p></Card></main>
    <footer className="border-t bg-white py-6 text-center text-sm text-muted">{t('landing.footer')}</footer></div>
}
