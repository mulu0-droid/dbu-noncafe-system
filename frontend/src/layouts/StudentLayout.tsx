import { useEffect, useState } from 'react'
import { NavLink, Outlet, useNavigate } from 'react-router-dom'
import { LogOut, Menu, X } from 'lucide-react'
import { Logo } from '../components/ui'
import { useAuth } from '../auth/useAuth'
import { LanguageSwitcher, useI18n, type Key } from '../i18n'
const links: [string, Key][] = [['/dashboard', 'nav.dashboard'], ['/eligibility', 'nav.eligibility'], ['/apply', 'nav.apply'], ['/my-application', 'nav.myApplication'], ['/notifications', 'nav.notifications']]
export default function StudentLayout() {
  const [open, setOpen] = useState(false); const { user, logout } = useAuth(); const nav = useNavigate(); const { t } = useI18n()
  const close = () => setOpen(false)
  const signOut = async () => { close(); await logout(); nav('/') }
  useEffect(() => { // Esc closes the mobile menu
    if (!open) return
    const h = (e: KeyboardEvent) => { if (e.key === 'Escape') setOpen(false) }
    window.addEventListener('keydown', h); return () => window.removeEventListener('keydown', h) }, [open])
  const cls = ({ isActive }: { isActive: boolean }) => `rounded-lg px-3 py-2.5 text-sm font-semibold md:py-2 ${isActive ? 'bg-brand/10 text-brand' : 'text-muted hover:text-ink'}`
  return <div className="min-h-screen">
    {open && <div className="fixed inset-0 z-30 bg-slate-900/30 md:hidden" aria-hidden onClick={close} />}
    <header className="relative z-40 border-b border-slate-200 bg-white"><div className="mx-auto flex max-w-6xl items-center justify-between gap-3 px-4 py-2.5">
      <div className="min-w-0 flex-1 md:flex-none"><Logo /></div>
      <nav id="main-nav" aria-label={t('nav.main')} className={`${open ? 'flex' : 'hidden'} absolute left-0 right-0 top-full flex-col gap-1 border-b border-slate-200 bg-white p-3 shadow-lg md:static md:flex md:flex-1 md:flex-row md:flex-wrap md:border-0 md:p-0 md:shadow-none md:justify-center`}>
        {links.map(([to, k]) => <NavLink key={to} to={to} className={cls} onClick={close}>{t(k)}</NavLink>)}
        <button onClick={signOut} className="mt-1 flex items-center gap-2 rounded-lg border-t border-slate-200 px-3 py-3 text-left text-sm font-semibold text-red-600 md:hidden"><LogOut className="h-4 w-4" aria-hidden />{t('nav.signOut')}</button></nav>
      <div className="flex flex-none items-center gap-2 sm:gap-3"><span className="hidden max-w-[10rem] truncate text-sm text-muted xl:block">{user?.name}</span>
        <LanguageSwitcher />
        <button onClick={signOut} className="hidden items-center gap-1.5 whitespace-nowrap rounded-lg border border-slate-300 px-3 py-2 text-sm font-semibold text-ink hover:bg-slate-50 md:inline-flex"><LogOut className="h-4 w-4" aria-hidden />{t('nav.signOut')}</button>
        <button className="grid h-10 w-10 place-items-center rounded-lg border border-slate-300 md:hidden" aria-label={open ? t('nav.closeMenu') : t('nav.openMenu')} aria-expanded={open} aria-controls="main-nav" onClick={() => setOpen(!open)}>{open ? <X /> : <Menu />}</button></div></div></header>
    <main className="mx-auto max-w-6xl px-4 py-8"><Outlet /></main></div>
}
